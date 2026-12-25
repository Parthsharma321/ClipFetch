@echo off
title ClipFetch - Fast Local Wi-Fi / Hotspot Mode
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0start-fast-wifi.ps1"
pause
