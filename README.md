# YT Downloader

A Material 3 Android app for downloading videos and playlists from YouTube and other sites supported by yt-dlp. Save as video or MP3, pick the quality, and track progress in real time.

[![Build and Release APK](https://github.com/TheYoch1/YTDownloader/actions/workflows/release.yml/badge.svg)](https://github.com/TheYoch1/YTDownloader/actions/workflows/release.yml)
[![Latest release](https://img.shields.io/github/v/release/TheYoch1/YTDownloader)](https://github.com/TheYoch1/YTDownloader/releases/latest)
[![License](https://img.shields.io/github/license/TheYoch1/YTDownloader)](LICENSE)

## Features

- Download single videos or whole playlists
- Save as video or MP3 audio
- Choose video quality
- Tag audio files with title and artist metadata
- Search from inside the app
- Custom filename pattern (`$title`, `$artist`, `$channel`, `$playlist`)
- Live download progress and notifications
- History log and error log
- Built-in update checks for the app, and a "Force Update Engine" button in Settings that pulls the latest yt-dlp

## Install

1. Open the [latest release](https://github.com/TheYoch1/YTDownloader/releases/latest).
2. Download `YT-Downloader_v13.apk` and open it on your Android phone.
3. Allow installs from your browser or file manager if Android asks.

Requires Android 8.0 (API 26) or newer. The app checks for new versions on launch and offers to update.

## Under the hood

- Kotlin and Jetpack Compose (Material 3)
- [youtubedl-android](https://github.com/JunkFood02/youtubedl-android) for yt-dlp and FFmpeg
- Package: `com.aistudio.ytdownloader.abx`

The yt-dlp engine updates itself, so downloads keep working when sites change.

## Building and releasing

Pushes to `main` build a signed APK on GitHub Actions and publish it as a release. The release number comes from `APP_VERSION` in `.github/workflows/release.yml`. Raise that number before pushing a change you want installed apps to pick up as an update.

The build needs these repository secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. If any are missing, the build fails instead of signing with a debug key.

To build locally you need JDK 17 and Gradle 8.9: `gradle assembleRelease`.

## Disclaimer

Only download content you have the right to save. You are responsible for following the terms of the sites you use and the laws where you live.

## License

Apache License 2.0. See [LICENSE](LICENSE).
