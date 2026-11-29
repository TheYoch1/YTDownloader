package com.aistudio.ytdownloader

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

object UpdateInstaller {
    suspend fun download(context: Context, url: String, onProgress: (Int) -> Unit): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "updates")
            dir.mkdirs()
            dir.listFiles()?.forEach { it.delete() }
            val target = File(dir, "update.apk")
            val client = OkHttpClient.Builder().followRedirects(true).followSslRedirects(true).build()
            val request = Request.Builder().url(url).header("User-Agent", "YTDownloader-Updater").build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("Server returned " + resp.code)
                val body = resp.body ?: throw IOException("Empty response")
                val total = body.contentLength()
                var lastPercent = -1
                body.byteStream().use { input ->
                    target.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        var read = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            read += n
                            if (total > 0) {
                                val p = (read * 100 / total).toInt()
                                if (p != lastPercent) {
                                    lastPercent = p
                                    onProgress(p)
                                }
                            }
                        }
                    }
                }
                if (total > 0 && target.length() != total) {
                    throw IOException("Download was incomplete, please try again")
                }
            }
            target
        }

    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()

    fun openPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:" + context.packageName)
        )
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun install(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".provider", file)
        val intent = Intent(Intent.ACTION_VIEW)
        intent.setDataAndType(uri, "application/vnd.android.package-archive")
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}

@Composable
fun UpdateDialog(updateInfo: UpdateInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // 0 = ask, 1 = downloading, 2 = downloaded, 3 = error
    var phase by remember { mutableStateOf(0) }
    var percent by remember { mutableStateOf(0) }
    var errorText by remember { mutableStateOf("") }
    var needsPermission by remember { mutableStateOf(false) }
    var apk by remember { mutableStateOf<File?>(null) }

    fun doInstall() {
        val f = apk
        if (f == null) return
        if (!UpdateInstaller.canInstall(context)) {
            needsPermission = true
            try {
                UpdateInstaller.openPermissionSettings(context)
            } catch (e: Exception) {
                errorText = e.message ?: "Could not open settings"
                phase = 3
            }
            return
        }
        needsPermission = false
        try {
            UpdateInstaller.install(context, f)
        } catch (e: Exception) {
            errorText = e.message ?: "Could not start the installer"
            phase = 3
        }
    }

    fun startDownload() {
        phase = 1
        percent = 0
        scope.launch {
            try {
                val f = UpdateInstaller.download(context, updateInfo.url) { p -> percent = p }
                apk = f
                phase = 2
                doInstall()
            } catch (e: Exception) {
                errorText = e.message ?: "Download failed"
                phase = 3
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (phase != 1 && !updateInfo.mandatory) onDismiss() },
        title = { Text("Update Available") },
        text = {
            Column {
                when (phase) {
                    0 -> Text("Version " + updateInfo.latest_version + " is ready. It will download inside the app and install over your current version.")
                    1 -> {
                        Text("Downloading update... " + percent + "%")
                        Spacer(modifier = Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { percent / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    2 -> Text(
                        if (needsPermission)
                            "Allow this app to install updates in the settings that just opened, then come back and tap Install."
                        else
                            "Download finished. Tap Install to update."
                    )
                    else -> Text("Update failed: " + errorText)
                }
            }
        },
        confirmButton = {
            when (phase) {
                0 -> TextButton(onClick = { startDownload() }) { Text("Download") }
                1 -> TextButton(onClick = { }, enabled = false) { Text("Downloading") }
                2 -> TextButton(onClick = { doInstall() }) { Text("Install") }
                else -> TextButton(onClick = { startDownload() }) { Text("Try again") }
            }
        },
        dismissButton = {
            if (!updateInfo.mandatory && phase != 1) {
                TextButton(onClick = onDismiss) { Text("Later") }
            }
        }
    )
}
