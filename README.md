<div align="center">

# ClipFetch

**Multi-Platform Media Downloader — Windows Desktop App, Localhost Web App & 100% Standalone Android APK**

Download videos, audio, songs, stories, reels, shorts, and photo carousels from **YouTube, Instagram, Facebook, X (Twitter), Spotify, Snapchat, and TikTok** in any format with timestamp trimming, chapters, live previews, in-player quality switching, VPN/proxy control, built-in updater, and exact file sizes.

![PC](https://img.shields.io/badge/PC%20Desktop-v3.1.1-0078D4?style=for-the-badge&logo=windows&logoColor=white)
![Android](https://img.shields.io/badge/Android-v4.1.1-FF4747?style=for-the-badge&logo=android&logoColor=white)
![Web](https://img.shields.io/badge/Web%20Engine-FastAPI%20%2B%20yt--dlp-009688?style=for-the-badge&logo=fastapi&logoColor=white)
![License](https://img.shields.io/badge/License-MIT-22C55E?style=for-the-badge)

**Developed by Parth Sharma** · *© 2026 Parth Sharma · MIT License*

---

[Downloads](#-ready-to-download-builds) •
[Repo Layout](#-repository-structure) •
[Supported Platforms](#-supported-platforms--formats) •
[PC & Web Architecture](#-pc--localhost-web-architecture) •
[Android Architecture](#-android-build-structure--architecture) •
[Serial History & Fixes](#-serial-version-history--every-problem--fix) •
[Build Locally](#-building-locally)

</div>

---

## 📦 Ready-to-Download Builds

Precompiled builds are organized into separate folders directly in `main`:

| Platform | Folder | Build File | Size | Notes |
| :--- | :--- | :--- | :---: | :--- |
| **Windows Installer (`x64`)** | [`builds/pc/`](./builds/pc/) | [`ClipFetch-Setup-v3.1.1.exe`](./builds/pc/ClipFetch-Setup-v3.1.1.exe) | `36.06 MB` | **Recommended** — Branded setup wizard, auto-installs FFmpeg + Deno via fast parallel GitHub CDN, in-app missing-tools popup, registers in **Installed apps** |
| **Windows Portable (`x64`)** | [`builds/pc/`](./builds/pc/) | [`ClipFetch.exe`](./builds/pc/ClipFetch.exe) | `33.97 MB` | Standalone windowed GUI executable *(no installation, zero console popups)* |
| **Android (`arm64-v8a`)** | [`builds/android/`](./builds/android/) | [`ClipFetch-v4.1.1-app-arm64-v8a-release.apk`](./builds/android/ClipFetch-v4.1.1-app-arm64-v8a-release.apk) | `59.61 MB` | Recommended for modern 64-bit phones *(100% offline, no PC needed)* |
| **Android (`armeabi-v7a`)** | [`builds/android/`](./builds/android/) | [`ClipFetch-v4.1.1-app-armeabi-v7a-release.apk`](./builds/android/ClipFetch-v4.1.1-app-armeabi-v7a-release.apk) | `53.27 MB` | For older 32-bit Android devices |

---

## 🗂️ Repository Structure

Every version of ClipFetch is cleanly separated into its own folder:

```text
ClipFetch/
├── web/                       # Localhost / browser version (FastAPI engine + UI + launcher scripts)
│   ├── app.py                 # Core backend, extractors, exact size probing, streaming downloads & FFmpeg trim
│   ├── requirements.txt       # Python dependencies
│   ├── start.bat / start.ps1  # Launch localhost web app (http://127.0.0.1:8000)
│   ├── start-fast-wifi.*      # Share over same Wi-Fi / hotspot (~2 ms latency)
│   ├── start-tailscale.*      # Private encrypted access anywhere via Tailscale
│   └── static/                # Responsive UI (index.html, app.js, styles.css, manifest.json, icons)
│
├── pc/                        # Windows/Linux desktop build & Inno Setup installer source files
│   ├── desktop.py             # Native pywebview launcher (free port + CREATE_NO_WINDOW patch)
│   ├── ClipFetch.spec         # PyInstaller single-file GUI bundle config (console=False)
│   ├── version_info.txt       # Windows EXE metadata (Parth Sharma, v3.1.1.0, MIT License)
│   └── installer/             # Inno Setup 6 wizard script, info pages & custom BMP banners
│       ├── ClipFetch.iss
│       ├── INFO_BEFORE.txt
│       ├── INFO_AFTER.txt
│       ├── wizard-banner.bmp
│       └── wizard-small.bmp
│
├── android/                   # 100% standalone offline Android Kotlin app (v4.1.1)
│   └── app/src/main/          # Activities, MediaExtractors, FastDownloader, FastFFmpeg, layouts & themes
│
├── builds/                    # Ready-to-download compiled binaries
│   ├── pc/                    # ClipFetch-Setup-v3.1.1.exe, ClipFetch.exe & SHA-256 README
│   └── android/               # arm64-v8a & armeabi-v7a release APKs & README
│
├── .github/workflows/         # GitHub Actions build workflows (updated for web/ & pc/)
├── LICENSE                    # MIT License (© 2026 Parth Sharma)
└── README.md
```

---

## 🌐 Supported Platforms & Formats

| Platform | Supported Media | Preview Engine | Special Features |
| :--- | :--- | :--- | :--- |
| **YouTube** | Videos, Shorts, Music, Post-live streams, Community Posts | In-player quality switcher (PC) · `ExoPlayer` + locked `youtube-nocookie.com/embed/` (Android) | Chapters strip, description-timestamp fallback, `4K → 144p`, raw format IDs, exact probed sizes |
| **Instagram** | Reels, Video Posts, Single Photos & Multi-Image Carousels | Aspect-ratio matched player + quality picker + swipeable Photo Lightbox | Fast parallel `Googlebot/2.1` + desktop HTML + DASH manifest parser (`~2.9s`), auto mobile-safe H.264 for short VP9 Reels |
| **Facebook** | Videos, Reels, `fb.watch`, Watch Posts & Photo Posts | Aspect-ratio matched player + quality picker + Photo Lightbox | Optional cookies support for login-gated posts, exact sizes |
| **X (Twitter)** | Videos, GIFs, Photos & Multi-Photo Posts | Aspect-ratio matched player + quality picker + Photo Lightbox | `FxTwitter` API fast extractor with full `WxH` variant dimensions + `yt-dlp` fallback |
| **Spotify** | Track links (`open.spotify.com/track/...`, `spotify.link/...`) | Custom dark Spotify mini-player with 30s preview & gradient vector play button | Strict title/artist matching (`ytsearch8` + 3 fallback queries + penalty scoring), exact `m4a`/`opus` source sizes, embedded HD album cover art & tags |
| **Snapchat** | Spotlights, public snaps & mixed **video + photo stories** | Clean `.1034.IRZXSOY` MP4 preview + photo gallery | Universal thumbnail-bucket zero-watermark rule, `.1023.IRZXSOY` photo stories, `/embed` & scoped creator-profile fallback, optional proxy routing |
| **TikTok** | Videos & multi-photo slideshows | Watermark-free HD/SD player + photo grid | `tikwm` API + `yt-dlp` fallback, optional proxy routing, clear VPN guidance when ISP-blocked |

### Export Formats

| Category | Formats | Options & Controls |
| :--- | :--- | :--- |
| **Video** | `MP4`, `MKV`, `WebM`, `MOV`, `AVI`, `GIF` | `Best`, `4K`, `1440p`, `1080p`, `720p`, `480p`, `360p`, `240p`, `144p` · **Universal H.264 / AAC** toggle · Palette-optimized GIF (FPS & width sliders) |
| **Audio Only** | `MP3`, `M4A`, `WAV`, `FLAC`, `OGG`, `OPUS`, `AAC` | `320`, `256`, `192`, `128`, `96`, `48 kbps` · **Direct (no re-encode)** for native `M4A` & `OPUS` |
| **Photos** | `Original`, `JPG`, `PNG`, `WebP` *(+ `BMP`, `TIFF` on PC)* | Multi-photo selector, uniform square grid, fullscreen lightbox, JPG/WebP quality (`50–100%`), optional `.ZIP` bundle |
| **Raw Formats** | Any stream ID (`e.g. 137+140`) | Filter by `All`, `Video+Audio`, `Video`, `Audio` with codec, bitrate, protocol & exact byte sizes |

---

## 💻 PC & Localhost Web Architecture

The localhost browser version lives in [`web/`](./web/) and powers both direct browser access (PC, Wi-Fi, Tailscale) and the packaged Windows desktop app built from [`pc/`](./pc/).

```mermaid
flowchart LR
    UI["Browser / pywebview Window<br/>(web/static/)"] <--> API["FastAPI Backend<br/>(web/app.py)"]
    Launcher["pc/desktop.py<br/>(Free port + No-Console patch)"] --> API
    API --> YTDLP["yt-dlp + Deno<br/>(Videos, Audio, Chapters, YT Posts)"]
    API --> GDL["gallery-dl + FxTwitter<br/>(IG / FB / X Photos & Carousels)"]
    API --> FFM["FFmpeg / ffprobe<br/>(Trim, Merge, GIF, Audio Transcode)"]
    API --> META["Pillow + mutagen<br/>(Image Convert, ZIP, ID3/Cover Art)"]
    API --> STREAM["Direct Device Stream<br/>(... By ClipFetch.<ext>)"]
```

### Key PC `v3.1.1` Capabilities
- **Exact File Sizes Everywhere:** `HEAD` + `GET Range: bytes=0-0` probing (up to 16 streams) mirrored directly into `yt-dlp`'s selector resolver across YouTube, Instagram, Facebook, X/Twitter, carousels, and Spotify source audio (`m4a`/`opus`).
- **In-Player Quality Switcher:** Translucent quality button + dropdown inside the video preview player for all platforms, supporting both muxed streams and adaptive HD/4K video paired with a synced hidden `<audio>` track.
- **Branded Windows Installer (`Inno Setup 6`):** Custom dark `ClipFetch v2.1.0` banners, full Welcome / Information / License / Quick-Start pages, clean upgrade-in-place `AppId`, and registration inside **Windows Settings → Apps → Installed apps**.
- **Full Mobile Parity:** Sequential **Downloads** queue with live tab `%`, smart **`AUTO CUT`**, exact **`H:M:S` Pick** modal, Settings modal (`Light | Dark` pill, Default H.264, Auto-load, Notifications, Logs, Update `yt-dlp`), description-timestamp chapters fallback, and Recent Downloads multi-select delete.
- **Zero Console Popups & Safe Logging:** `pc/desktop.py` injects `CREATE_NO_WINDOW` / `SW_HIDE` on every child process and redirects `None` stdio to `%LOCALAPPDATA%\ClipFetch\clipfetch.log`.

---

## 📱 Android Build Structure & Architecture

The Android app (`com.parthsharma.clipfetch`) lives in [`android/`](./android/) and is a **100% standalone offline Kotlin application** — no PC, cloud backend, or external server needed. It embeds Python, `yt-dlp`, `FFmpeg`, `Media3 ExoPlayer`, and a custom parallel HTTP Range downloader directly inside the APK.

```mermaid
flowchart TD
    UI["MainActivity.kt<br/>(In-place Dark/Light Theme, Queue, Trim, Chapters, Settings)"] --> EXT["MediaExtractors.kt<br/>(YT Innertube, IG Googlebot/DASH, FxTwitter, Spotify)"]
    EXT -->|Fallback / Full Info| YT["ClipFetchApp.kt<br/>(youtubedl-android + QuickJS Bypass)"]
    UI --> PREVIEW["Preview Layer<br/>(ExoPlayer + Direct youtube-nocookie Embed)"]
    UI --> DL{"Download Router"}
    DL -->|Non-YT Direct HTTPS| FAST["FastDownloader.kt<br/>(4x Parallel Range + Byte Pause/Resume)"]
    DL -->|Non-YT Trim / IG H.264| FFM["FastFFmpeg.kt<br/>(Direct libffmpeg Stream-Copy & Superfast H.264)"]
    DL -->|YT / Audio / Fallback| YT
    FAST & FFM & YT --> OUT["Downloads/ClipFetch/<br/>+ MediaStore Scan + Live % Notification"]
```

### Android Stack
| Component | Library / Tool | Purpose |
| :--- | :--- | :--- |
| Language & UI | Kotlin · Material Components | Native UI with in-place Dark/Light theming (zero reload) |
| Offline Engine | `youtubedl-android:0.18.1` + embedded `FFmpeg` | Standalone extraction, merging, trimming & audio encoding |
| Video Preview | `Media3 ExoPlayer 1.5.1` + locked `WebView` | Hardware-accelerated playback + direct YouTube embed fallback |
| Image Loading | `Coil` | Smooth thumbnail, cover art & carousel photo loading |
| Notifications | `NotificationCompat` (`IMPORTANCE_LOW`) | Silent live `%`, speed & progress bar in notification shade |

---

## 🛠️ Serial Version History — Every Problem & Fix

Everything built across both **PC / Web** and **Android**, recorded in exact chronological order with the problem encountered, root cause, and fix applied.

### Part A — Localhost Web App & Windows PC Desktop

| Version | Feature / Problem | Root Cause | Fix Applied |
| :--- | :--- | :--- | :--- |
| **PC `v1.0`** | Built localhost YouTube downloader with format & timestamp selection | Needed fast browser-based UI with accurate trimming | Created **FastAPI + yt-dlp + FFmpeg** app (`app.py`, `static/`) with dark UI, `MP4/MKV/WebM/MOV/AVI/GIF`, `Audio Only` (`320→48 kbps`), direct `M4A/OPUS`, and raw format IDs |
| **PC `v1.1`** | Side spaces empty on wide monitors; MP4 converted to MP3 instead of direct audio; missing file sizes | Fixed container width; audio forced re-encoding; no per-format size lookup | Expanded fluid full-width responsive layout; downloaded native audio streams directly; added `48 kbps` bitrate; displayed live exact format size beside `Full video` |
| **PC `v1.2`** | Multi-platform expansion + phone access | Users wanted IG/FB/X/Spotify & mobile access | Added **Instagram, Facebook, X (Twitter), and Spotify** (custom 30s preview mini-player + HD album art/tags); added `start-fast-wifi.*` & `start-tailscale.*` scripts for LAN/remote phone access |
| **PC `v1.3`** | Slow mobile downloads; premature `"Downloaded"` badge; `"Video by "` filename prefix; IG preview/trim broken | Buffering on server disk before sending; wrong preview stream selection; extra photo tab shown on videos | Streamed directly to device (no `downloads/` copy), renamed files to `<title> By ClipFetch.<ext>`, auto-loaded pasted links, hid Photos tab on videos, selected combined video+audio preview stream |
| **PC `v1.4`** | Mismatched file sizes (`74.2 MB` shown vs `35.7 MB` downloaded); YT Community Posts failed (`tab` error) | Format selector picked different codec/stream than size estimator; `yt-dlp` treated YT post URLs as channel tabs | Aligned exact format ID matching between size estimator and downloader; added dedicated **YouTube, Facebook & X post** photo extraction + aspect-ratio photo preview |
| **PC `v1.5`** | Photos cropped in preview; uneven multi-photo grid | Fixed aspect container cut portrait/tall photos | Added **fullscreen photo lightbox**, **multi-photo carousel slider**, uncropped original-ratio previews, and uniform square grid in Format & Quality |
| **PC `v1.6`** | Trimmed video animation stuck at `12%` then kept spinning after download finished | Indeterminate/stale progress state from FFmpeg trim wasn't parsed in real time | Added real FFmpeg trim progress parsing + top-right **Refresh** button; packaged standalone Windows GUI `.exe` via **PyInstaller + pywebview** with **Parth Sharma / MIT License** metadata |
| **PC `v1.7`** | Clicking any button flashed a PowerShell window for 1–2ms; downloads kept a console popup open | Child `subprocess.Popen` calls (`ffmpeg`, `ffprobe`, `deno`) inherited visible Windows console flags | Monkey-patched `subprocess.Popen.__init__` in `desktop.py` with `CREATE_NO_WINDOW` and `SW_HIDE`, plus safe file-backed `stdout`/`stderr` redirect for `uvicorn` |
| **PC `v2.0.0`** | Spotify downloaded the wrong song while preview played the right one; PC lacked mobile features & proper Windows installer | Single loose `ytsearch` picked covers/remixes; portable `.exe` didn't register in **Installed apps** | Upgraded Spotify matcher (`ytsearch8` × 3 queries, strict title token overlap, artist match & bad-term penalties + `Source match:` readout); ported mobile parity (**Settings**, `Light \| Dark` pill, **Downloads** queue, `AUTO CUT`, `H:M:S` `Pick` modal, YT description chapters, IG `/share/` `Googlebot/2.1`, multi-select delete); added **Inno Setup 6** installer |
| **PC `v2.1.0`** | Inaccurate sizes on IG/FB/X/Spotify; no quality selector inside PC video preview; sparse 2nd installer window; cluttered repo root | `_head_content_length` lacked `Range` fallback & capped probing at 4 streams; `_compute_resolved_sizes` read stale `yt-dlp` estimates; Inno Setup jumped straight to License; mixed root files | Added `GET Range: bytes=0-0` fallback, probed up to 16 streams + mirrored exact sizes across YT/IG/FB/X/carousels/**Spotify**; added translucent in-player quality picker + synced `<audio>` for adaptive HD/4K; added branded **Inno Setup** banners, **Welcome**, **InfoBefore**, **License** & **InfoAfter** Quick Start; reorganized repo cleanly into [`web/`](./web/), [`pc/`](./pc/), [`android/`](./android/), and [`builds/`](./builds/) |
| **PC `v3.0.0–v3.0.1`** | False `"v3.0.0 → v3.6.5"` update popup on PC; Settings & VPN modals not scrollable / clipped | `/api/app-update` matched Android release tags; `.modal-card` lacked max-height scroll | Scoped PC updater strictly to `pc-v*` tags / `ClipFetch-Setup-vX.Y.Z.exe` assets; fixed `.modal-backdrop` + `.modal-card` flex scrolling; added full Android `v4.0.3` parity (Snapchat, TikTok, FB Stories, VPN/proxy profiles, unified Raw Formats) |
| **PC `v3.1.0–v3.1.1`** *(Current)* | IG/FB carousels dropped photos or silent-video URLs; carousel `yt-dlp` fallback crashed on photo slides; Snapchat stories out of order | `_build_formats_list()` omitted `"url"`; carousel fallback ran without `playlist_items`; Snapchat HTML wasn't sorted by `timestampInSec` | Preserved every photo & video in post order with FFmpeg `audio_url` muxing & `item_index` / `playlist_items`; populated `"url"` in `_build_formats_list()`; marked silent clips `acodec: "none"` (`MP4 (No audio)`); sorted Snapchat 24h `snapList` oldest → newest with age labels |

---

### Part B — Standalone Android App (`v1.0` → `v4.1.1`)

| Version | Problem Faced | Root Cause | Fix Applied |
| :--- | :--- | :--- | :--- |
| **`v1.0–v2.0`** | GitHub Actions APK crashed immediately on tap | Missing native packaging & R8 stripping `youtubedl-android` / Jackson reflection classes | Built **locally on Windows** (JDK 17 + SDK 35 + Gradle 8.10.2), enabled `useLegacyPackaging = true`, disabled R8 (`isMinifyEnabled = false`), added crash-log capture & `SEND` Share intent |
| **`v2.1–v2.8`** | Missing raw formats, stuck Cancel button, slow fetches, broken video previews, black paused frames, YT embed loophole/ads, portrait fullscreen flipping sideways | Slow `yt-dlp` fallback for everything; ad hosts & external navigation unblocked in WebView; unoptimized orientation lock | Added Raw Formats tab, Pause/Resume + speed readout + auto-hide Cancel, Share/Delete in Recent Downloads, aspect-ratio `ExoPlayer` preview, ad-host blocking & embed URL lock, portrait/landscape orientation detection |
| **`v2.9–v3.0.1`** | YouTube fetch/download hung **~90s** before starting; Arabic auto-dubbed audio picked (`140-0`) | `youtubedl-android:0.18.1` force-appended `--js-runtimes quickjs:.../libqjs.so`, hanging Cortex-A55 CPUs for `74–90s` | Reflected `YoutubeDL.quickJsPath` to a dummy path in `ClipFetchApp.executeYtDlpFast()` (**`93.9s → 19.7s`**, peak **`4.59 MiB/s`**); prioritized `original` / `default` audio tracks over `dubbed` |
| **`v3.1.0–v3.1.1`** | Instagram `/share/` fetch took **`24.3s`**; inaccurate IG/X/FB sizes; missing in-player quality picker & download queue | Chrome UA hit IG login wall instead of bot metadata; unprobed `HEAD` sizes; single-task downloader | Switched IG redirect UA to **`Googlebot/2.1`** (**`24.3s → 2.9s`**, 8.4× faster!); parsed ISO-8601 `PT...S` duration & FxTwitter `WxH`; probed HTTPS `HEAD`/`Range` sizes (**`8.48 MB` pill vs `8.50 MB` file**); added `btnPlayerQuality` selector pill + sequential **Download Queue** |
| **`v3.2.0–v3.2.1`** | IG only showed `720p`; H.264 transcode bloated `8.5 MB → 45.6 MB`; `4K AV1 [0-17]` trim took `2m 42s`; square videos rotated landscape; queue header cluttered | Missing IG DASH manifest; `-preset ultrafast -crf 22` blew up bitrate; forcing re-encode on 4K AV1; strict `height > width` check | Parallel `Googlebot` + Chrome HTML + `parseIgDashManifest()` (**`Best`→`240p`** + `avc1`/`vp09`); tuned `-preset superfast -crf 25 -maxrate 2600k -bufsize 5200k` (**`45 MB → 12.1 MB`**); kept instant `-c copy` for 4K/AV1 (`15s`); fixed portrait/square (`h >= w`); renamed to `Downloads`; added `Select` multi-delete & `Delete All` |
| **`v3.2.2–v3.2.3`** | `Universal H.264 / AAC` toggle showed identical sizes across qualities | OFF branch still scored `avc1 (2) > av01 (1)` | Flipped OFF comparator to `av01 (3) > vp9 (2) > avc1 (1)` (verified on `1080p`: ON=`252.9 MB H.264` vs OFF=`135.6 MB AV1`) |
| **`v3.3.0`** | Pause/Resume restarted at `0%`; leftover `.part` files; H.264 defaulted ON; no Settings/Logs/Theme; `"no PC needed"` label | `--force-overwrites` wiped partial bytes on Resume | Persisted `task.activeStem` + `--continue --no-overwrites` on Resume; auto-clean `.part`/`.ytdl` (`cleanTempPartFiles()`); defaulted H.264 `OFF`; added **animated launch splash**, top-right **Settings** (Dark/Light theme, H.264 default, Auto-load, Storage summary, Clean temp, Update `yt-dlp`, **Check Logs**, About/MIT License) |
| **`v3.4.0`** | Cancelling task #1 wiped `Pause`/`Cancel` buttons on task #2; choppy animations; laggy IG VP9 playback on `SM-A127F` | Unscoped `finally` block cleared new active task's controls; Exynos 850 lacks VP9/AV1 HW decoder | Guarded `execute*Task` `catch`/`finally` with `activeTask?.id == task.id`; forced `progressActionsRow` visible for active/paused queue; auto-preferred native `avc1` on IG & auto-transcoded short VP9 Reels (`≤ 120s`); switched to fluid `PathInterpolator(0.22f, 1f, 0.36f, 1f)` animations |
| **`v3.5.0`** | YouTube long video preview went black & died after seeking 2–3 min; floating trim slider showed raw seconds (`1321.91`); manual re-encode toggle | Nested `<iframe>` + `loadDataWithBaseURL` + synchronous `oldWv.destroy()` logged `cr_AwContents: destroyed WebView`; unformatted `RangeSlider` labels | Switched to **direct `youtube-nocookie.com/embed/` `loadUrl()`** in a single `WebView` with mobile Chrome UA, ad blocking & JS time-sync (verified live seeking `0:00 → 7:46 → 8:37`, zero black screen!); added `MM:SS` `setLabelFormatter`; made **`AUTO CUT`** automatic (`≤ 45s` `≤ 1080p` H.264 = accurate re-encode, longer/4K/AV1/VP9 = instant `-c copy`); upgraded to **PC-style Timestamp Range** card |
| **`v3.6.0`** | Theme toggle refreshed entire page; Android 12/13 showed duplicate static OS logo; large YT downloads hit `quickjs` hang; long trims stuck on `"Preparing fast download…"`; bottom black strip on YT embed | `setDefaultNightMode()` recreated Activity; OS splash showed icon before custom overlay; aggressive `16` chunks triggered HTTP 403 → bogus QuickJS retry; `mediaFrame minHeight="200dp"` (`400px`) > `16:9` embed (`355px`) | Added `uiMode` to `configChanges` + **`applyThemeInPlace()`** (zero reload!); added **Classic Light Theme**; skipped QuickJS retry mid-download + tuned `6` chunks / `10M` chunk size / `ffmpeg_i:-reconnect`; parsed live FFmpeg `time=HH:MM:SS` progress; added **`Pick` exact `H:M:S` wheel dialog**; set `minHeight="0dp"` + exact `16:9` inner-width embed sizing & hid overlapping `YOUTUBE` badge |
| **`v3.6.1`** | Summary box & `AUTO CUT` bar stayed dark on Light toggle; faint status icons in Settings/Logs; failed YT fetch masked as `1 photo` | `applyThemeInPlace` missed `txtSummary` & `badgeAutoCut.parent`; `--ignore-no-formats-error` + photo fallback ran on YT | Explicitly re-skinned `txtSummary`, `badgeAutoCut`, and green badges; applied `WindowInsetsControllerCompat` dark status-bar icons on Light dialogs; disabled `--ignore-no-formats-error` & photo fallback for YouTube watch links |
| **`v3.6.2`** | Chapters strip missing on mobile YT videos; no download notification %; Light theme reverted to Dark on relaunch | `extractYoutubeFast()` ignored `shortDescription` chapters; no `NotificationChannel`; `onCreate()` skipped `applyThemeInPlace()` & `.apply()` was async | Added `parseChaptersFromDescription()` for both Innertube & `yt-dlp` fallback, styled **bold red timestamp** PC-style pills with scrollbar; added silent **`clipfetch_downloads` notification channel** showing live `%`, speed & progress bar; called `applyThemeInPlace(..., animateFade = false)` in `onCreate()` + synchronous `.commit()` |
| **`v3.6.3`** | Settings still said `"Dark theme"` when Light was on; video title stayed white-on-white in Light; 4–5s black delay before splash; red circle behind ExoPlayer play button | Static switch label; `recolorTextRecursive` skipped `previewCard && isWebPreviewActive`; heavy engine init starved UI thread; `bg_ctrl_circle.xml` used `#CCFF4747` | Replaced switch with clear **`Light \| Dark`** segmented pill + dynamic heading & soft dividers; fixed `txtTitle`/`txtMeta` recoloring; delayed `clipfetch-engine-init` (`450ms`, `MIN_PRIORITY`) & started logo visible immediately (`1080ms`); changed play button circle to translucent `#80000000` |
| **`v3.6.4`** | VLC displayed `"unknown"` / code name; `Open with` hid `Just once` & `Always`; ugly emoji Spotify play button | Opaque `FileProvider` URI without `MediaStore` lookup; `Intent.createChooser()` strips `Just once`/`Always`; Unicode `"▶"`/`"⏸"` `TextView` | Resolved real **`MediaStore` URI** + `EXTRA_TITLE`/`title` extras; launched `Intent.ACTION_VIEW` directly for native **`Just once` / `Always`** sheet; redesigned Spotify button as `ImageButton` with gradient green ripple circle (`bg_sp_play_circle.xml`) & vector `ic_play`/`ic_pause` |
| **`v3.6.5`** | Recent Downloads Select bar & dots stayed dark in Light; white `spControls` inside dark Spotify card; blank 2–3s dark screen before splash | Un-themed `historySelectBar` & hardcoded `#12151C` dots; `spControls` reused Light `bg_input`; `ic_splash_blank` showed blank OS rectangle on dark-mode phones | Re-skinned `historySelectBar` & replaced dots with `p.surface` + soft rings; created dedicated dark-glass `bg_sp_controls.xml`; restored `@mipmap/ic_launcher_round` in `values-v31`/`values-night-v31` with `splashScreen.setOnExitAnimationListener { it.remove() }` for instant `t = 0ms` logo handoff |
| **`v3.7.0–v3.9.3`** | Missing IG Stories, Snapchat watermarks/photos/wrong snap, TikTok support, Android 15 edge-to-edge overlap, notification actions & YT mid-download 403s | Shared Story ID prefix; `.27` watermarked bucket; missing `.1023` photos; missing window insets | Added multi-story carousel, universal **thumbnail-bucket `.1034.IRZXSOY` zero-watermark rule**, `.1023.IRZXSOY` photo stories, Snapchat & TikTok support, `applyEdgeToEdgeInsets()`, upgraded notification bar (`Pause`/`Resume` + `Cancel` + actual size summary), and in-app VPN Control |
| **`v4.0.0–v4.0.3` / PC `v3.0.0`** | Stale media after error, missing FB Stories, no built-in updater, mixed stories missing from Raw Formats, YT 720p cap & 8–10% restart, `snapchat://` WebView hijack | Stale UI state on catch; `IOS` client capped YT at 720p & threw 403 in `FastDownloader`; unblocked `snapchat://` redirects | Auto-clear media on error; **Facebook Stories + Login**; **`Raw Formats` shows all story videos & photos** (`Photo` chip); **`VPN` button beside Settings** + **Custom Proxy Profiles (Snapchat & TikTok)**; **built-in GitHub Releases App Updater**; YT routed cleanly through `yt-dlp (visionos)` (full `1440p`/`4K`, zero restart); blocked `snapchat://` redirects + `450 KB` profile scan |
| **`v4.1.0–v4.1.1`** *(Current)* | IG/FB mixed carousels dropped items or crashed on photo slides; silent carousel videos couldn't use fast download; Snapchat 24h stories unordered | `/p/` rewritten to `/reel/`; carousel fallback lacked `--playlist-items`; `vcodec: null` progressive MP4s filtered out; unsorted HTML snaps | Preserved full IG/FB mixed photo + video carousels with `video+audio` pairing, `storyItemIndex` + `--playlist-items <k>` + resolved `webpage_url`, honest **`MP4 (No audio)`** fast path for genuinely silent clips, progressive MP4 retention, and Snapchat 24h `snapList` sorted **oldest → newest** with relative age |

---

## 🔧 Hardware & Codec Notes

Tested live on a **Samsung Galaxy A12s (`SM-A127F`, Exynos 850, Android 13 / SDK 33, `arm64-v8a`)**:
- Hardware decoders via `dumpsys media.player`: **`OMX.Exynos.avc.dec` (H.264)**, `OMX.Exynos.hevc.dec`, `OMX.Exynos.vp8.dec`, `OMX.Exynos.mpeg4.dec` — **no VP9 or AV1 hardware decoder**.
- Because of this, ClipFetch offers **Universal H.264 / AAC** (`OFF` by default for smaller native AV1/VP9 downloads on modern devices; toggle `ON` for buttery playback on older hardware), prefers native `avc1` on Instagram, and auto-transcodes short VP9-only Reels (`≤ 120s`) using compact `-preset superfast -crf 25 -maxrate 2600k -bufsize 5200k`.

---

## 🚀 Building Locally

### Run Localhost / Browser Web App (`web/`)
```powershell
# Localhost (http://127.0.0.1:8000)
.\web\start.ps1

# Share on same Wi-Fi / Hotspot
.\web\start-fast-wifi.ps1

# Private remote access via Tailscale
.\web\start-tailscale.ps1
```

### Build PC Desktop `.exe` & Windows Installer (`pc/`)
```powershell
# 1. Install build tools
.\.venv\Scripts\python.exe -m pip install -U pyinstaller pywebview "yt-dlp[default]" gallery-dl

# 2. Build standalone ClipFetch.exe
.\.venv\Scripts\pyinstaller.exe --clean --noconfirm .\pc\ClipFetch.spec
# Output: dist\ClipFetch.exe

# 3. Compile Windows Setup installer (requires Inno Setup 6)
& "$env:LOCALAPPDATA\Programs\Inno Setup 6\ISCC.exe" /DSourceExe="..\..\dist\ClipFetch.exe" .\pc\installer\ClipFetch.iss
# Output: dist\ClipFetch-Setup-v3.1.1.exe
```

### Build Android APKs Locally (`android/`, JDK 17 + Android SDK 35 + Gradle 8.10.2)
```powershell
$env:JAVA_HOME = "C:\Android\jdk\jdk-17.0.21.1+2"
$env:ANDROID_HOME = "C:\Android"
Set-Location ".\android"
& "C:\Android\gradle\gradle-8.10.2\bin\gradle.bat" assembleRelease --no-daemon
# Outputs in android\app\build\outputs\apk\release\
#   app-arm64-v8a-release.apk
#   app-armeabi-v7a-release.apk
#   app-universal-release.apk
```

### Optional Cookies (PC Web / Desktop)
Click **Cookies** in the top bar to select a browser (`Firefox` works best on Windows) or paste/upload a Netscape `cookies.txt` file (stored locally in `.auth/` — never committed to git).

### Keeping Extractors Up to Date
- **PC / Web:** `.\.venv\Scripts\python.exe -m pip install -U "yt-dlp[default]" gallery-dl` (or **Settings → Update yt-dlp Engine** in the app)
- **Android:** Open **Settings → Update yt-dlp Engine**

---

<div align="center">

**MIT License** · Copyright © 2026 **Parth Sharma**

See [`LICENSE`](./LICENSE) for full terms.

</div>
