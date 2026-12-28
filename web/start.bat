@echo off
title ClipFetch - Localhost YouTube Downloader
cd /d "%~dp0"

set "VENV_PY=.venv\Scripts\python.exe"
set "VENV_PIP=.venv\Scripts\pip.exe"
if exist "..\.venv\Scripts\python.exe" (
    set "VENV_PY=..\.venv\Scripts\python.exe"
    set "VENV_PIP=..\.venv\Scripts\pip.exe"
)

if not exist "%VENV_PY%" (
    echo Creating Python virtual environment...
    python -m venv "..\.venv" 2>nul
    if errorlevel 1 (
        "%LOCALAPPDATA%\Programs\Python\Python312\python.exe" -m venv "..\.venv"
    )
    set "VENV_PY=..\.venv\Scripts\python.exe"
    set "VENV_PIP=..\.venv\Scripts\pip.exe"
    "%VENV_PY%" -m pip install --upgrade pip
    "%VENV_PIP%" install -r requirements.txt
)

echo.
echo Starting ClipFetch at http://127.0.0.1:8000 ...
echo Press Ctrl+C to stop the server.
echo.
start "" "http://127.0.0.1:8000"
"%VENV_PY%" -m uvicorn app:app --host 127.0.0.1 --port 8000
pause
