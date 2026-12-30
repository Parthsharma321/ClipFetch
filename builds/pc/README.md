# ClipFetch — PC Builds (Windows `v3.0.1`)

Standalone Windows desktop builds for **ClipFetch** packaged with **PyInstaller** + **pywebview** (Edge WebView2) and an **Inno Setup 6** installer that registers cleanly in **Windows Settings → Apps → Installed apps**.

Source & build scripts live in [`../../pc/`](../../pc/) (shared web backend & UI in [`../../web/`](../../web/)).

| File | Type | Size | Notes | SHA-256 |
| :--- | :--- | :---: | :--- | :--- |
| [`ClipFetch-Setup-v3.0.1.exe`](./ClipFetch-Setup-v3.0.1.exe) | **Windows Installer** *(Recommended)* | `35.57 MB` | Branded setup wizard with welcome/info pages, installs to Programs, appears in **Installed apps** with icon, publisher, version, Start Menu & Desktop shortcuts, and clean uninstaller | `47E33DA0DA2ABC291871AE4A62AAACD066037CAAEBE0A6DAFF3F97433D331702` |
| [`ClipFetch.exe`](./ClipFetch.exe) | Portable `.exe` | `33.95 MB` | Run directly with no installation required (zero PowerShell / cmd popup flashes) | `11F2CBD6E84CF9D7ADCD3FD3FD029053B554D9D68334FA349EF386D65F15609D` |

## What's New in `v3.0.1`
- **Fixed False Update Popup:** `/api/app-update` now compares PC strictly against `pc-v*` tags or versioned `ClipFetch-Setup-vX.Y.Z.exe` assets (never against Android-only tags like `v3.6.5`).
- **Scrollable Modals:** Added `max-height: calc(100vh - 40px)`, `overflow-y: auto`, and sleek thin scrollbars to `.modal-card` / `.modal-backdrop` so **Settings** and **VPN & Network Control** fit cleanly and scroll smoothly on any screen height.

## What's Included from `v3.0.0` (Full Android `v4.0.3` Feature Parity)
- **Snapchat Support (Zero Watermark):** Spotlights, snaps & mixed **video+photo stories** (`.1034.IRZXSOY` clean MP4 + `.1023.IRZXSOY` photo stories + `/embed` fallback).
- **TikTok Support (No Watermark):** HD/SD videos & multi-photo slideshows via `tikwm` + `yt-dlp` fallback.
- **Instagram & Facebook Stories:** Cookie-authenticated story support with unified multi-select story carousel.
- **VPN & Network Control Modal:** Top-bar **`VPN`** button beside `Settings` with live IP/country lookup (`ipwho.is`), **Test All 7 Sites**, and **Custom Proxy Profiles (Snapchat & TikTok)**.
- **Raw Formats Upgrade:** Added **`Photo`** filter chip and lists **every video & photo** (`story-1`..`story-N`) for mixed stories.

## How to Install (Recommended)
1. Download [`ClipFetch-Setup-v3.0.1.exe`](./ClipFetch-Setup-v3.0.1.exe).
2. Double-click to run the setup wizard (no admin password required for current-user install; choose **All users** if you want `Program Files\ClipFetch\`).
3. ClipFetch appears in **Start Menu**, **Desktop** *(optional)*, and **Windows Settings → Apps → Installed apps** with a clean uninstaller.
4. Windows SmartScreen may warn on first run because this open-source binary is unsigned — click **More info → Run anyway**.

**Developer:** Parth Sharma · **License:** MIT License (`© 2026 Parth Sharma`)
