# ClipFetch — Android Builds (`v3.6.5`)

100% standalone offline Android APKs — **no PC or server required**. Built with Kotlin, `youtubedl-android`, embedded `FFmpeg`, `Media3 ExoPlayer`, and a custom 4× parallel HTTPS downloader.

| APK File | Architecture | Size | Best For | SHA-256 |
| :--- | :--- | :---: | :--- | :--- |
| [`ClipFetch-v3.6.5-app-arm64-v8a-release.apk`](./ClipFetch-v3.6.5-app-arm64-v8a-release.apk) | `arm64-v8a` | `59.5 MB` | Modern 64-bit Android phones *(Recommended)* | `225AF9825ECC2EB5C969F20AEDD5F6A139C292AA40FFAB292C9D2C255BB79E43` |
| [`ClipFetch-v3.6.5-app-armeabi-v7a-release.apk`](./ClipFetch-v3.6.5-app-armeabi-v7a-release.apk) | `armeabi-v7a` | `53.1 MB` | Older 32-bit Android phones | `F0E860E8E7BF34837E3C48D68531B5880A701322A50CC2F47846D7C065D05F5A` |

> **Note on Universal APK (`198.1 MB`):** GitHub rejects individual repository files larger than `100 MB`. Both architecture-specific APKs above cover virtually all Android devices and are stored directly in this folder. If you need the combined `universal` APK, attach it to a **GitHub Release** from `dist/android/ClipFetch-v3.6.5-app-universal-release.apk` after building locally.

## How to Install
1. Download the matching APK (`arm64-v8a` for almost all phones from 2018+).
2. Tap the downloaded APK on your phone and allow **Install unknown apps** if prompted.
3. Open **ClipFetch** — the offline engine initializes silently in the background.
4. All saved media goes directly to **`Downloads/ClipFetch/`**.

**Developer:** Parth Sharma · **License:** MIT License (`© 2026 Parth Sharma`)
