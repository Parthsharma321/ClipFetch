# ClipFetch — PC Builds (Windows `v2.1.0`)

Standalone Windows desktop builds for **ClipFetch** packaged with **PyInstaller** + **pywebview** (Edge WebView2) and an **Inno Setup 6** installer that registers cleanly in **Windows Settings → Apps → Installed apps**.

Source & build scripts live in [`../../pc/`](../../pc/) (shared web backend & UI in [`../../web/`](../../web/)).

| File | Type | Size | Notes | SHA-256 |
| :--- | :--- | :---: | :--- | :--- |
| [`ClipFetch-Setup-v2.1.0.exe`](./ClipFetch-Setup-v2.1.0.exe) | **Windows Installer** *(Recommended)* | `35.55 MB` | Branded setup wizard with welcome/info pages, installs to Programs, appears in **Installed apps** with icon, publisher, version, Start Menu & Desktop shortcuts, and clean uninstaller | `9992DA44A04807B64D927DE8DAF30E2F95865E84A719E96EED14931F90E5C1A6` |
| [`ClipFetch.exe`](./ClipFetch.exe) | Portable `.exe` | `33.93 MB` | Run directly with no installation required (zero PowerShell / cmd popup flashes) | `DA35B2614BD7284566D72285A040CC29D5ECDE678D3E30A18297A2A785D2C6D2` |

## What's New in `v2.1.0`
- **Exact File Sizes on Every Platform:** Upgraded HEAD + `GET Range: bytes=0-0` size probing (up to 16 streams), mirrored probed sizes back into `yt-dlp` resolution selectors for YouTube, Instagram, Facebook, X/Twitter, and Spotify source audio (`m4a`/`opus`).
- **In-Player Quality Switcher:** Added a translucent quality selector button inside the video preview player for all platforms, supporting both muxed streams and adaptive HD/4K video + synced audio.
- **Improved Setup Wizard:** Full branded Inno Setup 6 wizard with custom `ClipFetch v2.1.0` banners, **Welcome**, **Information** (supported platforms, what's new, system notes), **License**, and **Quick Start** pages.

## How to Install (Recommended)
1. Download [`ClipFetch-Setup-v2.1.0.exe`](./ClipFetch-Setup-v2.1.0.exe).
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
# Output: dist\ClipFetch-Setup-v2.1.0.exe
```

**Developer:** Parth Sharma · **License:** MIT License (`© 2026 Parth Sharma`)
