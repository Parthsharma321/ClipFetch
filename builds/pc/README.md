# ClipFetch — PC Builds (Windows `v3.0.0`)

Standalone Windows desktop builds for **ClipFetch** packaged with **PyInstaller** + **pywebview** (Edge WebView2) and an **Inno Setup 6** installer that registers cleanly in **Windows Settings → Apps → Installed apps**.

Source & build scripts live in [`../../pc/`](../../pc/) (shared web backend & UI in [`../../web/`](../../web/)).

| File | Type | Size | Notes | SHA-256 |
| :--- | :--- | :---: | :--- | :--- |
| [`ClipFetch-Setup-v3.0.0.exe`](./ClipFetch-Setup-v3.0.0.exe) | **Windows Installer** *(Recommended)* | `35.57 MB` | Branded setup wizard with welcome/info pages, installs to Programs, appears in **Installed apps** with icon, publisher, version, Start Menu & Desktop shortcuts, and clean uninstaller | `5A53B6F8E5F021DEF3F52FF2DCB038F222A7B2DC2342F763777FBE5C6D937E2A` |
| [`ClipFetch.exe`](./ClipFetch.exe) | Portable `.exe` | `33.95 MB` | Run directly with no installation required (zero PowerShell / cmd popup flashes) | `8CB5F37F24E4A9E3F4EADF45A471A03E583B797938B4035B1A9A488C66498C7B` |

## What's New in `v3.0.0` (Full Android `v4.0.3` Feature Parity)
- **Snapchat Support (Zero Watermark):** Spotlights, snaps & mixed **video+photo stories** (`.1034.IRZXSOY` clean MP4 using the universal thumbnail-bucket rule + `.1023.IRZXSOY` photo stories + `/embed` fallback).
- **TikTok Support (No Watermark):** HD/SD videos & multi-photo slideshows via `tikwm` + `yt-dlp` fallback.
- **Instagram & Facebook Stories:** Cookie-authenticated story support with unified multi-select story carousel (`Select All` / `None` / `Raw Formats` / `Download All`).
- **VPN & Network Control Modal:** Top-bar **`VPN`** button beside `Settings` with live IP/country lookup (`ipwho.is`), **Test All 7 Sites**, and **Custom Proxy Profiles (Snapchat & TikTok)**.
- **Raw Formats Upgrade:** Added **`Photo`** filter chip and lists **every video & photo** (`story-1`..`story-N`) for mixed stories with direct 1-click download.
- **Built-In GitHub Releases App Updater:** Checks `Parthsharma321/ClipFetch/releases/latest` (silently on startup + **Check for App Update** in **Settings → About**).
- **Auto-Clear on Error & Clear VPN Guidance:** Failed link fetches clear previous media/preview immediately and surface clear VPN/proxy guidance for Snapchat & TikTok.

## How to Install (Recommended)
1. Download [`ClipFetch-Setup-v3.0.0.exe`](./ClipFetch-Setup-v3.0.0.exe).
2. Double-click to run the setup wizard (no admin password required for current-user install; choose **All users** if you want `Program Files\ClipFetch\`).
3. ClipFetch appears in **Start Menu**, **Desktop** *(optional)*, and **Windows Settings → Apps → Installed apps** with a clean uninstaller.
4. Windows SmartScreen may warn on first run because this open-source binary is unsigned — click **More info → Run anyway**.

## Optional: `ffmpeg`
For merging high-res video+audio, audio conversions, GIF export, and frame-accurate trimming, ensure `ffmpeg` is available on your Windows `PATH`.

## Rebuild the Installer Locally
```powershell
# 1. Build standalone ClipFetch.exe
.\.venv\Scripts\pyinstaller.exe --clean --noconfirm .\pc\ClipFetch.spec

# 2. Build Windows Setup installer (requires Inno Setup 6)
& "$env:LOCALAPPDATA\Programs\Inno Setup 6\ISCC.exe" /DSourceExe="..\..\dist\ClipFetch.exe" .\pc\installer\ClipFetch.iss
# Output: dist\ClipFetch-Setup-v3.0.0.exe
```

**Developer:** Parth Sharma · **License:** MIT License (`© 2026 Parth Sharma`)
