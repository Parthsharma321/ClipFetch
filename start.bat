@echo off
title ClipFetch - Localhost YouTube Downloader
cd /d "%~dp0"

if not exist ".venv\Scripts\python.exe" (
    echo Creating Python virtual environment...
    python -m venv .venv 2>nul
    if errorlevel 1 (
        "%LOCALAPPDATA%\Programs\Python\Python312\python.exe" -m venv .venv
    )
    ".venv\Scripts\python.exe" -m pip install --upgrade pip
    ".venv\Scripts\pip.exe" install -r requirements.txt
)

echo.
echo Starting ClipFetch at http://127.0.0.1:8000 ...
echo Press Ctrl+C to stop the server.
echo.
start "" "http://127.0.0.1:8000"
".venv\Scripts\python.exe" -m uvicorn app:app --host 127.0.0.1 --port 8000
pause
