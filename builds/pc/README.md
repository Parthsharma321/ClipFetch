# ClipFetch — PC Builds (Windows)

Standalone desktop wrapper for **ClipFetch** packaged with **PyInstaller** + **pywebview** (Edge WebView2) and the embedded **FastAPI + yt-dlp + gallery-dl + FFmpeg** engine.

| File | Platform | Size | Notes | SHA-256 |
| :--- | :--- | :---: | :--- | :--- |
| [`ClipFetch.exe`](./ClipFetch.exe) | Windows 10/11 (`x64`) | `33.0 MB` | Windowed GUI app — zero PowerShell / cmd popup flashes | `DDC0E92468E3B075F90B156B23DE18DDE5291DB8A9A02C57600D6E7667AC5354` |

## How to Run
1. Download [`ClipFetch.exe`](./ClipFetch.exe).
2. Double-click to launch — it automatically binds a free `127.0.0.1` port and opens the native desktop window (falling back to your browser if WebView2 isn't installed).
3. **Optional:** Ensure `ffmpeg` is available on your `PATH` for merging video+audio, audio conversions, GIF export, and frame-accurate trimming.
4. Windows SmartScreen may warn on first run because this open-source binary is self-built (unsigned) — click **More info → Run anyway**.

## Linux / Build From Source
See the root [README.md](../../README.md#pc-build-structure--architecture) to run from source or build with `pyinstaller ClipFetch.spec` on Windows or Linux.

**Developer:** Parth Sharma · **License:** MIT License (`© 2026 Parth Sharma`)
