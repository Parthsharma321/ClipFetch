# ClipFetch — PC Builds (Windows `v3.1.1`)

Standalone Windows desktop builds for **ClipFetch** packaged with **PyInstaller** + **pywebview** (Edge WebView2) and an **Inno Setup 6** installer that registers cleanly in **Windows Settings → Apps → Installed apps**.

Source & build scripts live in [`../../pc/`](../../pc/) (shared web backend & UI in [`../../web/`](../../web/)).

| File | Type | Size | Notes | SHA-256 |
| :--- | :--- | :---: | :--- | :--- |
| [`ClipFetch-Setup-v3.1.1.exe`](./ClipFetch-Setup-v3.1.1.exe) | **Windows Installer** *(Recommended)* | `36.06 MB` | Branded setup wizard with welcome/info pages, **auto-installs FFmpeg + FFprobe & Deno in ~17s via parallel GitHub CDN** (skips if already present) + in-app popup if missing, appears in **Installed apps**, and clean uninstaller | `EE8A3474456F7935AAD171CCE5AA89C5E7B8809DC3769CA6B3D5EB69EFA24A63` |
| [`ClipFetch.exe`](./ClipFetch.exe) | Portable `.exe` | `33.97 MB` | Run directly with no installation required (zero PowerShell / cmd popup flashes; includes in-app FFmpeg & Deno installer popup if missing) | `B08572E75001AA4635DCBA16B9FDA72C60A0F9B56E9A8BED53F37CD221AAD503` |

## What's New in `v3.1.1`
- **In-App Required Media Tools Popup:** If ClipFetch is installed or launched without FFmpeg + FFprobe or Deno, a popup explains why they are required for downloading/merging videos, audio, and YouTube files and offers a **1-click parallel GitHub CDN installer** right inside the app (with live `%` / `MB/s` progress, zero restart needed, plus `Install / Check FFmpeg & Deno` in Settings and clickable header health pills).
- **Installer Required Warnings:** Tasks page marks FFmpeg & Deno as `[Required]` and warns if unchecked or failed during Setup.
- **Fast Parallel FFmpeg + Deno Setup:** Switched FFmpeg from slow `gyan.dev` (`113.93 MB` zip @ `~9 KB/s`) to **`GyanD/codexffmpeg` GitHub CDN** (`34.97 MB` `.7z`, dynamically resolves latest release with pinned fallback) and downloads both FFmpeg + Deno (`42.18 MB` `.zip`) **simultaneously using 4 parallel HTTP Range `curl.exe` streams each** (`~16.9s` total, `4.55 MB/s` combined!), with live `%` / `MB/s` progress, native Inno Setup `.7z`/`.zip` extraction (`ArchiveExtraction=full`), flat install into `{app}\bin\`, auto-skip if already installed, safe User `PATH`, offline fallback, and clean uninstall.
- **Clean Exit & Installer/Uninstaller Fix:** Fixed lingering headless `ClipFetch.exe` background process on window close (`force_exit` + `window.events.closed` + `os._exit(0)`), added automatic `taskkill` cleanup in `ClipFetch.iss` before install/upgrade/uninstall (even if an older version is stuck), and regenerated the installer sidebar banner (`wizard-banner.bmp`) via `generate_banner.py` so it displays **`v3.1.1`** and all 7 platforms.
- **Carousel Raw Format URLs Fix:** Added `"url"` inside `_build_formats_list()` so carousel `muxed`, `vid_only`, and `aud_only` raw format entries resolve valid direct download URLs.
- **Carousel `playlist_items` Fix:** Added `item_index` to `DownloadRequest` and wired `noplaylist = False` + `playlist_items` in `_download_worker()` (both `info_opts` and `ydl_opts`) so individual Instagram/Facebook carousel slides download cleanly without crashing on photo slides.
- **Honest Silent-Video Metadata:** Reports `has_audio` and `"acodec": "none"` on genuinely silent carousel videos and labels them **`MP4 (No audio)`** in the UI.
- **Includes `v3.1.0` Improvements:** Full Instagram & Facebook mixed photo + video carousels with FFmpeg audio muxing (`audio_url`), plus Snapchat 24-hour stories sorted chronologically (`snapList` ascending by `timestampInSec`, oldest → newest) with interleaved fallback and relative age labels.

**Developer:** Parth Sharma · **License:** MIT License (`© 2026 Parth Sharma`)
