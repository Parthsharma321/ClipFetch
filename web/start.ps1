$ErrorActionPreference = "Stop"
Set-Location -Path $PSScriptRoot

$rootDir = Split-Path $PSScriptRoot -Parent
$venvPython = Join-Path $rootDir ".venv\Scripts\python.exe"
if (-not (Test-Path $venvPython)) {
    $venvPython = Join-Path $PSScriptRoot ".venv\Scripts\python.exe"
}
if (-not (Test-Path $venvPython)) {
    $sysPython = (Get-Command python -ErrorAction SilentlyContinue).Source
    if (-not $sysPython -or $sysPython -like "*WindowsApps*") {
        $sysPython = Join-Path $env:LOCALAPPDATA "Programs\Python\Python312\python.exe"
    }
    if (-not (Test-Path $sysPython)) {
        Write-Error "Python 3.12 not found. Run: winget install Python.Python.3.12"
    }
    $targetVenv = Join-Path $rootDir ".venv"
    & $sysPython -m venv $targetVenv
    $venvPython = Join-Path $targetVenv "Scripts\python.exe"
    & $venvPython -m pip install --upgrade pip
    & $venvPython -m pip install -r (Join-Path $PSScriptRoot "requirements.txt")
}

Write-Host "Starting ClipFetch at http://127.0.0.1:8000 ..." -ForegroundColor Cyan
Start-Process "http://127.0.0.1:8000"
& $venvPython -m uvicorn app:app --host 127.0.0.1 --port 8000
