# ClipFetch — Localhost Multi-Platform Media Downloader

A fast localhost web app built with **FastAPI**, **yt-dlp**, **gallery-dl**, **FFmpeg**, **Pillow**, **mutagen**, and **Deno** for downloading **videos, audio, songs, and photos** from **YouTube, Instagram, Facebook, X (Twitter), and Spotify** in any format — plus frame-accurate timestamp trimming and direct auto-download straight to your device.

## Supported Platforms

- **YouTube** — Videos, Shorts, Music, Chapters, Video+Audio, Audio-Only, Raw Streams
- **Instagram** — Reels, Video Posts, Photos & Multi-Image Carousels *(optional cookies supported for login-gated posts)*
- **Facebook** — Videos, Reels, `fb.watch`, Watch Posts & Photo Posts *(optional cookies supported)*
- **X (Twitter)** — Videos, GIFs, Photos & Multi-Photo Posts (uses `yt-dlp` + FxTwitter API fallback for full-resolution photos)
- **Spotify** — Single track links (`open.spotify.com/track/...`, `spotify.link/...`) matched automatically to audio with embedded **title, artist, year & HD album cover art**

## Formats

- **Video:** `MP4`, `MKV`, `WebM`, `MOV`, `AVI`, `GIF` (palette-optimized with adjustable FPS & width), quality selector (`Best`, `4K` → `144p`), and optional H.264/AAC MP4 compatibility
- **Audio Only:** `MP3`, `M4A`, `WAV`, `FLAC`, `OGG`, `OPUS`, `AAC` with bitrates `320 / 256 / 192 / 128 / 96 / 48 kbps` — plus **Direct (no re-encode)** for native `M4A` & `OPUS`
- **Photos:** `Original`, `JPG`, `PNG`, `WebP`, `BMP`, `TIFF` with adjustable JPG/WebP quality (`50–100%`), selectable multi-photo gallery, and optional `.ZIP` bundling
- **Raw Formats:** Pick any raw `yt-dlp` format ID or combine streams (e.g., `137+140`)

## Running the App

Double-click **`start.bat`**, or run in PowerShell:

```powershell
.\start.ps1
```

Then open **http://127.0.0.1:8000** in your browser.

## Access From Your Phone

### Option A: Same Wi-Fi / Hotspot (Fastest — `~2 ms` latency)
Double-click **`start-fast-wifi.bat`** (or run `.\start-fast-wifi.ps1`) and open the printed `http://<lan-ip>:8000` URL on your phone.

### Option B: Remote Access Anywhere (Tailscale — Private & Free)
1. Install **Tailscale** on your phone (Android/iOS) and sign in with the **same account** you use on this PC.
2. Double-click **`start-tailscale.bat`** (or run `.\start-tailscale.ps1`).
3. Open the printed **`http://<pc-name>.<tailnet>.ts.net:8000`** URL on your phone from anywhere — only devices logged into your Tailscale account can access it.

## Optional Cookies (for Instagram / Facebook / Private Posts)

Some Instagram and Facebook posts require login. Click **Cookies** in the top bar to select a browser (`Firefox` works best on Windows) or upload/paste a Netscape `cookies.txt` file (stored locally in `.auth/`).

## Keeping Extractors Up to Date

```powershell
.\.venv\Scripts\python.exe -m pip install -U "yt-dlp[default]" gallery-dl
```
