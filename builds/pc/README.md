# ClipFetch — PC Builds (Windows `v3.1.1`)

Standalone Windows desktop builds for **ClipFetch** packaged with **PyInstaller** + **pywebview** (Edge WebView2) and an **Inno Setup 6** installer that registers cleanly in **Windows Settings → Apps → Installed apps**.

Source & build scripts live in [`../../pc/`](../../pc/) (shared web backend & UI in [`../../web/`](../../web/)).

| File | Type | Size | Notes | SHA-256 |
| :--- | :--- | :---: | :--- | :--- |
| [`ClipFetch-Setup-v3.1.1.exe`](./ClipFetch-Setup-v3.1.1.exe) | **Windows Installer** *(Recommended)* | `35.60 MB` | Branded setup wizard with welcome/info pages, **auto-installs FFmpeg + FFprobe & Deno** (skips if already present), appears in **Installed apps** with icon, publisher, version, Start Menu & Desktop shortcuts, and clean uninstaller | `96970CDED9ECCA0A3A0FF6D2A25E602A1C98C331ECDA67E37F100BA6BFE799BF` |
| [`ClipFetch.exe`](./ClipFetch.exe) | Portable `.exe` | `33.96 MB` | Run directly with no installation required (zero PowerShell / cmd popup flashes) | `8B68BAE25631B9770DF8BAF95CA025ECCD394F8143AA43DF003724706AE5E87C` |

## What's New in `v3.1.1`
- **Automatic FFmpeg + FFprobe & Deno Setup:** Installer now includes checked-by-default tasks to download the official Windows x64 FFmpeg essentials build (`~114 MB`, extracting `ffmpeg.exe` & `ffprobe.exe` flat into `{app}\bin\`) and Deno JS runtime (`~42 MB`, `deno.exe` into `{app}\bin\`) with a live progress bar, auto-skips any already installed tool, adds `{app}\bin` to User `PATH` safely, handles offline installs gracefully, and removes only ClipFetch's `{app}\bin` files on uninstall — keeping the installer itself at **`35.60 MB`**.
- **Clean Exit & Installer/Uninstaller Fix:** Fixed lingering headless `ClipFetch.exe` background process on window close (`force_exit` + `window.events.closed` + `os._exit(0)`), added automatic `taskkill` cleanup in `ClipFetch.iss` before install/upgrade/uninstall (even if an older version is stuck), and regenerated the installer sidebar banner (`wizard-banner.bmp`) via `generate_banner.py` so it displays **`v3.1.1`** and all 7 platforms.
- **Carousel Raw Format URLs Fix:** Added `"url"` inside `_build_formats_list()` so carousel `muxed`, `vid_only`, and `aud_only` raw format entries resolve valid direct download URLs.
- **Carousel `playlist_items` Fix:** Added `item_index` to `DownloadRequest` and wired `noplaylist = False` + `playlist_items` in `_download_worker()` (both `info_opts` and `ydl_opts`) so individual Instagram/Facebook carousel slides download cleanly without crashing on photo slides.
- **Honest Silent-Video Metadata:** Reports `has_audio` and `"acodec": "none"` on genuinely silent carousel videos and labels them **`MP4 (No audio)`** in the UI.
- **Includes `v3.1.0` Improvements:** Full Instagram & Facebook mixed photo + video carousels with FFmpeg audio muxing (`audio_url`), plus Snapchat 24-hour stories sorted chronologically (`snapList` ascending by `timestampInSec`, oldest → newest) with interleaved fallback and relative age labels.

**Developer:** Parth Sharma · **License:** MIT License (`© 2026 Parth Sharma`)
