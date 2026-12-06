# Luma Player v3.2

![Version](https://img.shields.io/badge/version-3.2.0-b4690e?style=flat-square)
![Platform](https://img.shields.io/badge/Android-7.0%2B-3ddc84?style=flat-square)
![Engine](https://img.shields.io/badge/Media3-ExoPlayer%201.5.1%20%2B%20FFmpeg-38e8ff?style=flat-square)

**A modern Android video player built for universal format playback, minimal cinema controls, local media management, lag-free network streaming, and seamless in-place GitHub updates.**

Luma Player combines an on-device video library with a resilient playback engine powered by AndroidX Media3 and built-in FFmpeg audio decoding. It is designed to play virtually any local video or online stream smoothly without stalls, silent audio tracks, or crashes.

> **Latest Release (`v3.2.0`):** Download the installable **`LumaPlayer-v3.2.0.apk`** directly from this repository's [**GitHub Releases**](https://github.com/tamimpro/LumaPlayer/releases/latest) page.

## What's New in v3.2.0

- **Seamless In-Place Updates Without Uninstalling:** GitHub Actions now restores the repository's deterministic signing keystore (`debug.keystore.base64`) on every build so future release APKs upgrade cleanly in-place without requiring uninstallation. The in-app updater also bypasses HTTP caches and compares both `/releases/latest` and `/releases` to guarantee every new release is detected immediately.
- **Professional Cinema Studio Header:** Elevated obsidian-espresso gradient top headers with a subtle champagne-gold bottom hairline across all screens (Folders, Videos, Playlists, Stream, Folder Details, Settings, and Advanced Settings) for clear contrast and studio polish in both Light and AMOLED Dark themes.
- **Smooth Motion & Tactile Feedback Everywhere:** Added zoom-and-glide transitions when opening folders, loading videos into the player, and navigating Settings / Advanced Settings, animated video-thumbnail loading reveals, cascading list animations, and spring press feedback across every clickable option.

## Included from v3.0 – v3.1

- **In-App GitHub Releases Updater & Background Play Fix:** Automatically checks GitHub Releases on launch when online, downloads the APK in-app with a smooth animated progress bar and speed readout, handles Unknown App Sources permission, and includes crash-free one-tap background audio cancellation.
- **Universal Video & Audio Codec Engine (FFmpeg Built-In):** Full playback for MP4, MKV, WebM, AVI, MOV, FLV, TS/M2TS, M4V, 3GP, ASF, VOB, RMVB, and MXF containers plus HLS, MPEG-DASH, SmoothStreaming, and RTSP streams—with bundled FFmpeg decoding for **AC3, E-AC3 (Dolby Digital+), DTS, DTS-HD, TrueHD, MLP, FLAC, ALAC, Opus, Vorbis, WMA, MP2, MP3, AAC, and PCM** in-video audio tracks.
- **Lag-Free Online Streaming & Anti-Stall Watchdog:** True bandwidth-adaptive ABR streaming, shared OkHttp connection pooling, chunkless HLS start, deadlock-free progressive disk caching, and an automatic 3-tier anti-stall watchdog that detects buffering or frozen-frame stalls and self-recovers seamlessly.
- **Anti-Crash & Memory Shield:** Sanitizes custom HTTP headers/URIs, caps image memory with `onTrimMemory()` trimming, isolates AudioFX HAL failures, and automatically falls back to Software/FFmpeg decoding when hardware codecs fail.

## Features

### Local video library

- Scan and browse videos stored on your device across 23+ video container formats.
- Navigate video folders and open individual files.
- Organize videos with playlists and favourites.
- Keep a watch history and resume supported videos from their last playback position.
- View video information and manage files. Moving, renaming, and deleting files may require Android's **All files access** permission.

### Online video and streaming

- Open direct HTTP, HTTPS, and RTSP video links.
- Supports progressive streams (MP4, MKV, AVI, TS, WebM, FLV, MOV) plus **HLS** (`.m3u8`), **MPEG-DASH** (`.mpd`), **SmoothStreaming** (`.ism`), and **RTSP** streams.
- Add request headers when a stream requires them, including `Authorization`, `Cookie`, `Referer`, and `User-Agent`, as well as custom headers.
- Save stream bookmarks for convenient access later.
- Choose automatic protocol detection or a protocol option in the Stream screen.

### Playback experience

- Media3 ExoPlayer playback engine with hardware MediaCodec acceleration, bundled FFmpeg audio decoding, and automatic HW-to-SW fallback.
- HDR-aware playback window and display-capability detection.
- Bandwidth-adaptive ABR quality selection with manual quality override.
- Optional display refresh-rate matching on supported Android versions and displays.
- Playback speed control from **0.25× to 4×**, plus long-press **2× speed boost**.
- Aspect-ratio, zoom, and screen-orientation controls.
- Picture-in-Picture (PiP) and one-tap session background audio playback.
- Automatic playback-position saving and resume.

### Gesture controls

- Swipe vertically on the left side to adjust screen brightness.
- Swipe vertically on the right side to adjust media volume.
- Swipe horizontally to seek through a video.
- Double-tap to skip backward or forward.
- Pinch to zoom, with a configurable range.
- Lock the player screen to avoid accidental touches.
- Configure gesture options, skip intervals, and sensitivity in Settings.

### Subtitles and audio

- Select available audio and subtitle tracks.
- Load an external subtitle file.
- Customize subtitle size and appearance, and adjust subtitle synchronization.
- Use the built-in equalizer controls, presets, custom band levels, and audio boost where supported by the device.

### Additional playback tools

- A–B repeat for replaying a selected section.
- Sleep timer, including an option to pause at the end of the current video.
- Playback diagnostics and stream retry controls.

## Screens and navigation

The main interface is organized around four sections:

| Section | Purpose |
| --- | --- |
| **Folders** | Browse videos by device folder. |
| **Videos** | Explore the scanned video library. |
| **Playlists** | Manage playlists and saved collections. |
| **Stream** | Enter network video URLs, configure request headers, and manage stream bookmarks. |

Settings provide appearance, storage access, playback defaults, gesture, subtitle, and display-related options.

## Requirements

- Android **7.0 (API 24)** or later.
- Android Studio with the Android SDK platform required by the project (`compileSdk` 36.1).
- JDK 17 or later for the Gradle build environment.

Playback quality depends on the video file or stream, Android's available decoders, device hardware, display capabilities, and (for network playback) connection quality. HDR, 4K, high-frame-rate playback, and seamless refresh-rate switching cannot be guaranteed on every device.

## Build from source

### 1. Clone the repository

```bash
git clone https://github.com/tamimpro/LumaPlayer.git
cd LumaPlayer
```

### 2. Open in Android Studio

Open the cloned project folder in Android Studio and allow Gradle to sync. Install the Android SDK components requested by the IDE if they are not already installed.

### 3. Build a debug APK

On macOS or Linux:

```bash
./gradlew assembleDebug
```

On Windows:

```bat
gradlew.bat assembleDebug
```

The generated APK will be available at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

You can install it on a connected device with:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Permissions

Luma Player requests Android permissions for the features that need them. Depending on Android version and how you use the app, these can include:

- **Video/media access:** to scan and play local videos.
- **All files access:** used for broader file management, including moving, renaming, and deleting videos. Grant this only when you need those features.
- **Internet and network state:** to open online videos and streams and check network connectivity.
- **Foreground media playback, notifications, and wake lock:** to support media-session controls and continued playback where enabled.

You can review or change app permissions at any time in Android Settings. Only open stream URLs and provide request headers for content you are authorized to access. Standard HTTP connections are not encrypted; use HTTPS whenever the source supports it.

## Technology stack

- **Kotlin**
- **Jetpack Compose** and Material 3
- **AndroidX Media3 / ExoPlayer** for media playback and media sessions
- **Room** for local library data
- **DataStore Preferences** for app settings
- **OkHttp** for network data sources
- **Kotlin Coroutines and Flow** for asynchronous work and observable state
- **Coil** for media artwork and video-frame loading

## Project structure

The main application source is under `app/src/main/java/com/example/`.

```text
app/
└── src/main/java/com/example/
    ├── data/       # Local data, models, repositories, and preferences
    ├── player/     # Playback service, player screen, and playback state
    └── ui/         # Compose screens, components, and theme
```

## Privacy

The app's Settings screen describes the video library and preferences as on-device and states that the app has no ads, analytics, or cloud tracking. Network access is used for online playback. Review the requested Android permissions and the source code before building or distributing your own version.

## Contributing

Bug reports, ideas, and code contributions are welcome. For a bug report, include your Android version, device model, steps to reproduce the issue, and relevant logs where possible. Please avoid posting private stream URLs, cookies, authorization tokens, or other credentials in public issues.

1. Fork the repository.
2. Create a branch for your change.
3. Make and test your changes.
4. Open a pull request with a clear description of what changed.

## License

No `LICENSE` file is currently included in this repository. Until a license is added, assume that the source code is **not licensed for reuse or redistribution**. Contact the repository owner for permission before using or distributing the code.

---

**Repository:** [github.com/tamimpro/LumaPlayer](https://github.com/tamimpro/LumaPlayer)
