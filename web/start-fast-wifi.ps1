$ErrorActionPreference = "Stop"
Set-Location -Path $PSScriptRoot

$rootDir = Split-Path $PSScriptRoot -Parent
$venvPython = Join-Path $rootDir ".venv\Scripts\python.exe"
if (-not (Test-Path $venvPython)) {
    $venvPython = Join-Path $PSScriptRoot ".venv\Scripts\python.exe"
}
if (-not (Test-Path $venvPython)) {
    Write-Host "Virtual environment missing. Run web\start.bat first." -ForegroundColor Yellow
    exit 1
}

# Find current Wi-Fi / Ethernet IPv4 address (skips Tailscale, Loopback, Virtual)
$lanIp = (Get-NetIPAddress -AddressFamily IPv4 |
    Where-Object {
        $_.InterfaceAlias -notmatch "Loopback|Tailscale|vEthernet" -and
        $_.IPAddress -notlike "169.254.*"
    } |
    Select-Object -First 1).IPAddress

if (-not $lanIp) {
    Write-Error "Could not detect a Wi-Fi / LAN IP address. Connect to Wi-Fi or your phone hotspot first."
}

# Ensure Windows Firewall allows inbound port 8000 on local Wi-Fi / hotspot (only once)
$ruleName = "ClipFetch-LAN-8000"
if (-not (Get-NetFirewallRule -DisplayName $ruleName -ErrorAction SilentlyContinue)) {
    Write-Host "Adding one-time Windows Firewall rule for port 8000..." -ForegroundColor Yellow
    try {
        New-NetFirewallRule -DisplayName $ruleName -Direction Inbound -Protocol TCP -LocalPort 8000 -Action Allow -Profile Any -ErrorAction Stop | Out-Null
        Write-Host "Firewall rule added." -ForegroundColor Green
    } catch {
        Write-Host "Note: Run this script as Administrator once if your phone cannot open the Wi-Fi URL." -ForegroundColor Yellow
    }
}

Write-Host ""
Write-Host "==========================================================" -ForegroundColor DarkGray
Write-Host "  ClipFetch - ULTRA-FAST Direct Wi-Fi / Hotspot Mode" -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor DarkGray
Write-Host "  Laptop URL : http://${lanIp}:8000" -ForegroundColor White
Write-Host "  Phone URL  : http://${lanIp}:8000" -ForegroundColor Green
Write-Host "==========================================================" -ForegroundColor DarkGray
Write-Host ""
Write-Host "Connect your phone & laptop to the same Wi-Fi (or phone hotspot)." -ForegroundColor Gray
Write-Host "This bypasses Tailscale for ~2ms latency & maximum download speed!" -ForegroundColor Gray
Write-Host "Press Ctrl+C to stop the server." -ForegroundColor Gray
Write-Host ""

& $venvPython -m uvicorn app:app --host $lanIp --port 8000 --no-access-log
