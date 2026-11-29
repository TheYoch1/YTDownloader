package com.aistudio.ytdownloader

import android.app.Application
import android.media.MediaScannerConnection
import android.os.Environment
import java.io.File
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.ffmpeg.FFmpeg
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import androidx.work.*
import java.util.concurrent.TimeUnit

class YTDownloaderApp : Application() {
    companion object {
        var initError: String? = null
        lateinit var instance: YTDownloaderApp
    }

    @OptIn(DelicateCoroutinesApi::class)
    override fun onCreate() {
        super.onCreate()
        instance = this
        
        // 1. Global Crash Handler (Safe Fallback)
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            // Save the crash flag so SplashActivity knows we died fatally
            val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
            prefs.edit().putBoolean("crashed_last_time", true).commit()
            
            // Allow the default handler to kill the process to avoid zombification
            defaultHandler?.uncaughtException(thread, throwable)
        }

        try {
            // Note: YoutubeDL and FFmpeg init have been MOVED to SplashActivity
            // so they don't block the AppUpdater from running!
            NetworkMonitor.initialize(this)
            

            
            // Schedule periodic background updates using WorkManager
            val updateWorkRequest = PeriodicWorkRequestBuilder<UpdateWorker>(24, TimeUnit.HOURS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            
            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "YTDlpUpdateWork",
                ExistingPeriodicWorkPolicy.KEEP,
                updateWorkRequest
            )
            
            // Index any already-downloaded files with MediaStore so gallery
            // apps and attachment pickers (Photos, WhatsApp, etc.) can see
            // downloads made before the scanner fix.
            GlobalScope.launch(Dispatchers.IO) {
                try {
                    val defaultBase = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "YT Downloader")
                    defaultBase.walkTopDown()
                        .filter { it.isFile }
                        .forEach { f ->
                            try {
                                MediaScannerConnection.scanFile(this@YTDownloaderApp, arrayOf(f.absolutePath), null, null)
                            } catch (e: Exception) {}
                        }
                } catch (e: Exception) {}
            }

            // Try to update yt-dlp in the background on startup
            GlobalScope.launch(Dispatchers.IO) {
                try {
                    val status = YoutubeDL.getInstance().updateYoutubeDL(this@YTDownloaderApp, YoutubeDL.UpdateChannel.NIGHTLY)
                    if (status != null) {
                        kotlinx.coroutines.withContext(Dispatchers.Main) {
                            // Suppress toast so it's not annoying, or just keep it
                            android.util.Log.d("YTDownloaderApp", "yt-dlp core verified & up-to-date")
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        } catch (e: Exception) {
            initError = e.message ?: e.toString()
            e.printStackTrace()
        }
    }
}

// YoutubeDL/FFmpeg are normally initialized by SplashActivity, but the process
// can be recreated straight into MainActivity or DownloadService (process death,
// in-app update relaunch), which left downloads failing with "instance not
// initialized". ensureInitialized() makes every entry point safe.
object EngineInit {
    private val lock = Any()
    @Volatile private var done = false

    fun ensureInitialized() {
        if (done) return
        synchronized(lock) {
            if (done) return
            val ctx = YTDownloaderApp.instance
            try { YoutubeDL.getInstance().init(ctx) } catch (e: Exception) { /* already initialized */ }
            try { FFmpeg.getInstance().init(ctx) } catch (e: Exception) { /* already initialized */ }
            done = true
        }
    }
}
