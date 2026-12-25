@echo off
title ClipFetch - Tailscale Private Access
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0start-tailscale.ps1"
pause
