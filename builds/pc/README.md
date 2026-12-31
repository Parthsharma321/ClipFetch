# ClipFetch — PC Builds (Windows `v3.1.1`)

Standalone Windows desktop builds for **ClipFetch** packaged with **PyInstaller** + **pywebview** (Edge WebView2) and an **Inno Setup 6** installer that registers cleanly in **Windows Settings → Apps → Installed apps**.

Source & build scripts live in [`../../pc/`](../../pc/) (shared web backend & UI in [`../../web/`](../../web/)).

| File | Type | Size | Notes | SHA-256 |
| :--- | :--- | :---: | :--- | :--- |
| [`ClipFetch-Setup-v3.1.1.exe`](./ClipFetch-Setup-v3.1.1.exe) | **Windows Installer** *(Recommended)* | `35.58 MB` | Branded setup wizard with welcome/info pages, installs to Programs, appears in **Installed apps** with icon, publisher, version, Start Menu & Desktop shortcuts, and clean uninstaller | `1B53658F97206410518937E659BC60AE7BB99E891D49AAE3E013A6263B543DA9` |
| [`ClipFetch.exe`](./ClipFetch.exe) | Portable `.exe` | `33.96 MB` | Run directly with no installation required (zero PowerShell / cmd popup flashes) | `9ED84D18F8BFEB5E48E1E649D9D7131A9DFF9E1E17B50142DE9FFD60DE55E211` |

## What's New in `v3.1.1`
- **Carousel Raw Format URLs Fix:** Added `"url"` inside `_build_formats_list()` so carousel `muxed`, `vid_only`, and `aud_only` raw format entries resolve valid direct download URLs.
- **Carousel `playlist_items` Fix:** Added `item_index` to `DownloadRequest` and wired `noplaylist = False` + `playlist_items` in `_download_worker()` (both `info_opts` and `ydl_opts`) so individual Instagram/Facebook carousel slides download cleanly without crashing on photo slides.
- **Honest Silent-Video Metadata:** Reports `has_audio` and `"acodec": "none"` on genuinely silent carousel videos and labels them **`MP4 (No audio)`** in the UI.
- **Includes `v3.1.0` Improvements:** Full Instagram & Facebook mixed photo + video carousels with FFmpeg audio muxing (`audio_url`), plus Snapchat 24-hour stories sorted chronologically (`snapList` ascending by `timestampInSec`, oldest → newest) with interleaved fallback and relative age labels.

**Developer:** Parth Sharma · **License:** MIT License (`© 2026 Parth Sharma`)
