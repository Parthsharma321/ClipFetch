# ClipFetch — Android Builds (`v4.0.3`, `versionCode 55`)

100% standalone offline Android APKs — embeds Python, `yt-dlp`, `FFmpeg`, `Media3 ExoPlayer`, and a parallel HTTPS Range downloader. **No PC required.**

| APK | Architecture | Size | Notes | SHA-256 |
| :--- | :--- | :---: | :--- | :--- |
| [`ClipFetch-v4.0.3-app-arm64-v8a-release.apk`](./ClipFetch-v4.0.3-app-arm64-v8a-release.apk) | `arm64-v8a` | `59.60 MB` | **Recommended** for modern 64-bit Android phones | `7C567BA2CA73748A5A2D18D29B199B289385CD350359781DFEDB0E5A1773FF2A` |
| [`ClipFetch-v4.0.3-app-armeabi-v7a-release.apk`](./ClipFetch-v4.0.3-app-armeabi-v7a-release.apk) | `armeabi-v7a` | `53.26 MB` | For older 32-bit Android devices | `3E8187D37BC576223F0119B2898F0F99A5C2396AC67B60A63DD129AD` |

*(Universal APK stays in `android/app/build/outputs/apk/release/app-universal-release.apk` and GitHub Releases because GitHub limits normal repo files to 100 MB.)*

## What's New in `v4.0.3`
- **Full YouTube `1080p` / `1440p` / `2160p` Qualities:** `extractYoutubeFast()` now checks all Innertube clients and keeps the highest resolution (falling through to `yt-dlp` `visionos` whenever Innertube caps at `≤ 720p`). Removed the `ios,android,web_safari,mweb` override in `runYtDlpJson()` too.
- **No More YouTube `8–10%` Download Restart:** Routed YouTube downloads straight to `yt-dlp` (`visionos`), skipping `FastDownloader`'s `HTTP 403` slice retries on `googlevideo.com` so downloads start cleanly at `2+ MB/s` with zero restart or 35-second delay. Non-YouTube platforms keep `FastDownloader` untouched.
- **Snapchat Creator Profile HTML Cap Raised:** Increased hidden WebView HTML capture from `180 KB` → **`450 KB`** for Snapchat so `256 KB+` creator profiles are never truncated before searching for a Spotlight ID.

**Developer:** Parth Sharma · **License:** MIT License (`© 2026 Parth Sharma`)
