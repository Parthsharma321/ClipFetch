# ClipFetch — Android Builds (`v4.1.1`, `versionCode 57`)

100% standalone offline Android APKs — embeds Python, `yt-dlp`, `FFmpeg`, `Media3 ExoPlayer`, and a parallel HTTPS Range downloader. **No PC required.**

| APK | Architecture | Size | Notes | SHA-256 |
| :--- | :--- | :---: | :--- | :--- |
| [`ClipFetch-v4.1.1-app-arm64-v8a-release.apk`](./ClipFetch-v4.1.1-app-arm64-v8a-release.apk) | `arm64-v8a` | `59.61 MB` | **Recommended** for modern 64-bit Android phones | `DAC2420D168D233F449FBE7A4A14CBBF2E134C8AD11478BEBCDDEECCC1D441C4` |
| [`ClipFetch-v4.1.1-app-armeabi-v7a-release.apk`](./ClipFetch-v4.1.1-app-armeabi-v7a-release.apk) | `armeabi-v7a` | `53.27 MB` | For older 32-bit Android devices | `BE0C90BC45CB7786D276493C7DC4DA2CEB42008CF2E81C3CB38ED19F6703FCB5` |

*(Universal APK stays in `android/app/build/outputs/apk/release/app-universal-release.apk` and GitHub Releases because GitHub limits normal repo files to 100 MB.)*

## What's New in `v4.1.1`
- **Carousel Item Download Fix:** `yt-dlp` fallbacks for carousel items now pass `--playlist-items <k>` and use the resolved `/p/<shortcode>/` URL (`webpage_url`) instead of re-following `/share/` (~12s faster, never crashes on photo slides!).
- **Muted Carousel Video Fast Path & Label:** Allows direct `FastDownloader` for genuinely silent videos (`acodec == "none"` with zero audio tracks anywhere) and labels them clearly as **`MP4 (No audio)`**.
- **Progressive H.264 Retention:** Keeps progressive MP4 formats where `yt-dlp` sets `vcodec: null` instead of filtering them out.

**Developer:** Parth Sharma · **License:** MIT License (`© 2026 Parth Sharma`)
