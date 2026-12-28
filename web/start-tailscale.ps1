$ErrorActionPreference = "Stop"
Set-Location -Path $PSScriptRoot

function Find-Tailscale {
    $cmd = Get-Command tailscale -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    $defaultPath = "C:\Program Files\Tailscale\tailscale.exe"
    if (Test-Path $defaultPath) { return $defaultPath }
    return $null
}

$ts = Find-Tailscale
if (-not $ts) {
    Write-Host "Tailscale is not installed yet." -ForegroundColor Yellow
    Write-Host "Run: winget install --id Tailscale.Tailscale -e" -ForegroundColor Cyan
    exit 1
}

$rootDir = Split-Path $PSScriptRoot -Parent
$venvPython = Join-Path $rootDir ".venv\Scripts\python.exe"
if (-not (Test-Path $venvPython)) {
    $venvPython = Join-Path $PSScriptRoot ".venv\Scripts\python.exe"
}
if (-not (Test-Path $venvPython)) {
    Write-Host "Virtual environment missing. Run web\start.bat first." -ForegroundColor Yellow
    exit 1
}

$tsIp = (& $ts ip -4 2>$null | Select-Object -First 1)
if (-not $tsIp) {
    Write-Host ""
    Write-Host "Tailscale is not signed in yet. Opening Tailscale login..." -ForegroundColor Yellow
    & $ts up
    $tsIp = (& $ts ip -4 2>$null | Select-Object -First 1)
}

if (-not $tsIp) {
    Write-Error "Could not get your Tailscale IP. Please open Tailscale in the system tray, sign in, and try again."
}

$tsIp = $tsIp.Trim()
$dnsName = ""
try {
    $statusJson = (& $ts status --json 2>$null) | ConvertFrom-Json
    if ($statusJson.Self.DNSName) {
        $dnsName = $statusJson.Self.DNSName.TrimEnd(".")
    }
} catch {}

# Enable Tailscale Serve HTTP proxy on port 8000 (tailnet-only, no firewall popup needed)
& $ts serve --bg --http=8000 http://127.0.0.1:8000 | Out-Null

Write-Host ""
Write-Host "=====================================================" -ForegroundColor DarkGray
Write-Host "  ClipFetch + Tailscale (Private Access Active)" -ForegroundColor Cyan
Write-Host "=====================================================" -ForegroundColor DarkGray
Write-Host "  Local PC URL : http://127.0.0.1:8000" -ForegroundColor White
if ($dnsName) {
    Write-Host "  Phone URL    : http://${dnsName}:8000" -ForegroundColor Green
    $shortName = $dnsName.Split(".")[0]
    Write-Host "  Short URL    : http://${shortName}:8000" -ForegroundColor Green
} else {
    Write-Host "  Phone IP URL : http://${tsIp}:8000" -ForegroundColor Green
}
Write-Host "=====================================================" -ForegroundColor DarkGray
Write-Host ""
Write-Host "Open the Phone URL above on any device signed into your Tailscale account." -ForegroundColor Gray
Write-Host "Press Ctrl+C to stop the server." -ForegroundColor Gray
Write-Host ""

try {
    & $venvPython -m uvicorn app:app --host 127.0.0.1 --port 8000
} finally {
    Write-Host "Stopping Tailscale Serve proxy..." -ForegroundColor Gray
    & $ts serve --http=8000 off 2>$null | Out-Null
}
