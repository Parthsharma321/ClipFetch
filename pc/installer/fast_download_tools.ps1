<#
ClipFetch Setup — Fast Parallel Downloader for FFmpeg + FFprobe & Deno
Downloads official Windows x64 releases from GitHub CDN using parallel HTTP Range
streams (curl.exe) concurrently for both tools, with live progress reporting.
Developer: Parth Sharma | MIT License (c) 2026
#>
param(
  [Parameter(Mandatory = $true)][string]$OutDir,
  [int]$WantFFmpeg = 0,
  [int]$WantDeno = 0,
  [string]$ProgressFile = "",
  [string]$ResultFile = "",
  [int]$Streams = 4
)

$ErrorActionPreference = "Stop"
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$CurlExe = Join-Path $env:SystemRoot "System32\curl.exe"
if (-not (Test-Path $CurlExe)) {
  $cmd = Get-Command curl.exe -ErrorAction SilentlyContinue
  if ($cmd) { $CurlExe = $cmd.Source }
}

$FfmpegFallbackUrl = "https://github.com/GyanD/codexffmpeg/releases/download/9.1/ffmpeg-9.1-essentials_build.7z"
$DenoUrl = "https://github.com/denoland/deno/releases/latest/download/deno-x86_64-pc-windows-msvc.zip"

function Write-ProgressState([int]$Percent, [string]$Line1, [string]$Line2) {
  if (-not $ProgressFile) { return }
  try {
    $pct = [Math]::Max(0, [Math]::Min(100, $Percent))
    $tmp = "$ProgressFile.tmp"
    [System.IO.File]::WriteAllText($tmp, "$pct`r`n$Line1`r`n$Line2", [System.Text.Encoding]::ASCII)
    Move-Item -Path $tmp -Destination $ProgressFile -Force
  } catch {}
}

function Write-Result([hashtable]$Lines) {
  if (-not $ResultFile) { return }
  try {
    $content = ($Lines.GetEnumerator() | ForEach-Object { "$($_.Key)=$($_.Value)" }) -join "`r`n"
    [System.IO.File]::WriteAllText($ResultFile, $content + "`r`n", [System.Text.Encoding]::ASCII)
  } catch {}
}

function Resolve-FfmpegUrl() {
  try {
    $headers = @{ "User-Agent" = "ClipFetch-Setup" }
    $rel = Invoke-RestMethod -Uri "https://api.github.com/repos/GyanD/codexffmpeg/releases/latest" -Headers $headers -TimeoutSec 4
    $asset = $rel.assets | Where-Object { $_.name -match 'essentials_build\.7z$' } | Select-Object -First 1
    if ($asset -and $asset.browser_download_url) {
      return [string]$asset.browser_download_url
    }
  } catch {}
  return $FfmpegFallbackUrl
}

function Probe-Download([string]$Url) {
  # Follow redirects to final CDN URL and inspect exact Content-Length & Range support
  $finalUrl = $Url
  $length = [int64]0
  $ranges = $false
  try {
    $raw = & $CurlExe -sSIL --max-time 10 -o NUL -D - -w "`n__EFF_URL__:%{url_effective}`n" $Url 2>$null
    foreach ($h in ($raw -split "`r?`n")) {
      if ($h -match '^__EFF_URL__:(https?://\S+)') {
        $finalUrl = $Matches[1].Trim()
      } elseif ($h -match '^HTTP/\S+\s+\d+') {
        $length = [int64]0
        $ranges = $false
      } elseif ($h -match '^content-length:\s*(\d+)') {
        $length = [int64]$Matches[1]
      } elseif ($h -match '^accept-ranges:\s*bytes') {
        $ranges = $true
      }
    }
  } catch {}
  return @{ Url = $finalUrl; Length = $length; Ranges = $ranges }
}

function Start-CurlProcess([string]$Url, [string]$OutPath, [string]$RangeSpec) {
  $psi = New-Object System.Diagnostics.ProcessStartInfo
  $psi.FileName = $CurlExe
  $argsList = @("-sS", "-L", "--fail", "--retry", "3", "--retry-delay", "1", "--connect-timeout", "10", "--speed-limit", "1024", "--speed-time", "20")
  if ($RangeSpec) {
    $argsList += @("-r", $RangeSpec)
  }
  $argsList += @("-o", "`"$OutPath`"", "`"$Url`"")
  $psi.Arguments = $argsList -join " "
  $psi.UseShellExecute = $false
  $psi.CreateNoWindow = $true
  $psi.WindowStyle = [System.Diagnostics.ProcessWindowStyle]::Hidden
  $proc = New-Object System.Diagnostics.Process
  $proc.StartInfo = $psi
  [void]$proc.Start()
  return $proc
}

function Merge-Parts([string[]]$PartPaths, [string]$DestPath) {
  $tmpDest = "$DestPath.merging"
  if (Test-Path $tmpDest) { Remove-Item $tmpDest -Force -ErrorAction SilentlyContinue }
  $buf = New-Object byte[] (1024 * 1024)
  $outStream = [System.IO.File]::Create($tmpDest)
  try {
    foreach ($p in $PartPaths) {
      $inStream = [System.IO.File]::OpenRead($p)
      try {
        while (($read = $inStream.Read($buf, 0, $buf.Length)) -gt 0) {
          $outStream.Write($buf, 0, $read)
        }
      } finally {
        $inStream.Dispose()
      }
    }
  } finally {
    $outStream.Dispose()
  }
  if (Test-Path $DestPath) { Remove-Item $DestPath -Force -ErrorAction SilentlyContinue }
  Move-Item -Path $tmpDest -Destination $DestPath -Force
}

function Cleanup-Parts([string[]]$PartPaths) {
  foreach ($p in $PartPaths) {
    if ($p -and (Test-Path $p)) {
      Remove-Item $p -Force -ErrorAction SilentlyContinue
    }
  }
}

New-Item -ItemType Directory -Path $OutDir -Force | Out-Null
$results = @{
  "FFMPEG" = "SKIP"
  "DENO"   = "SKIP"
  "ERROR"  = ""
  "DONE"   = "0"
}

if (-not (Test-Path $CurlExe)) {
  $results["ERROR"] = "curl.exe not found"
  if ($WantFFmpeg -eq 1) { $results["FFMPEG"] = "FAIL" }
  if ($WantDeno -eq 1) { $results["DENO"] = "FAIL" }
  $results["DONE"] = "1"
  Write-Result $results
  exit 1
}

$targets = @()
if ($WantFFmpeg -eq 1) {
  Write-ProgressState 1 "Finding fastest official mirrors..." "Resolving FFmpeg & Deno on GitHub CDN..."
  $ffUrl = Resolve-FfmpegUrl
  $targets += @{
    Key    = "FFMPEG"
    Label  = "FFmpeg + FFprobe"
    Url    = $ffUrl
    Dest   = (Join-Path $OutDir "ffmpeg-essentials.7z")
    EstLen = [int64]36700000
  }
}
if ($WantDeno -eq 1) {
  if ($targets.Count -eq 0) {
    Write-ProgressState 1 "Finding fastest official mirrors..." "Resolving Deno on GitHub CDN..."
  }
  $targets += @{
    Key    = "DENO"
    Label  = "Deno JS runtime"
    Url    = $DenoUrl
    Dest   = (Join-Path $OutDir "deno.zip")
    EstLen = [int64]44200000
  }
}

if ($targets.Count -eq 0) {
  $results["DONE"] = "1"
  Write-Result $results
  exit 0
}

# Launch all targets simultaneously with parallel Range chunks
$totalExpected = [int64]0
$activeJobs = @()
$errors = New-Object System.Collections.Generic.List[string]

foreach ($t in $targets) {
  $probe = Probe-Download $t.Url
  $len = if ($probe.Length -gt 0) { $probe.Length } else { $t.EstLen }
  $totalExpected += $len

  $parts = @()
  $procs = @()
  $useMulti = ($probe.Length -gt (4 * 1024 * 1024)) -and $probe.Ranges -and ($Streams -gt 1)

  if ($useMulti) {
    $chunkSize = [int64][Math]::Ceiling($probe.Length / [double]$Streams)
    for ($i = 0; $i -lt $Streams; $i++) {
      $start = [int64]$i * $chunkSize
      if ($start -ge $probe.Length) { break }
      $end = if ($i -eq ($Streams - 1)) { $probe.Length - 1 } else { [Math]::Min($probe.Length - 1, $start + $chunkSize - 1) }
      $partPath = "$($t.Dest).part$i"
      if (Test-Path $partPath) { Remove-Item $partPath -Force -ErrorAction SilentlyContinue }
      $parts += $partPath
      $procs += Start-CurlProcess $probe.Url $partPath "$start-$end"
    }
  } else {
    $partPath = "$($t.Dest).part0"
    if (Test-Path $partPath) { Remove-Item $partPath -Force -ErrorAction SilentlyContinue }
    $parts += $partPath
    $procs += Start-CurlProcess $probe.Url $partPath ""
  }

  $activeJobs += @{
    Target   = $t
    Expected = $probe.Length
    Parts    = $parts
    Procs    = $procs
  }
}

$labels = ($targets | ForEach-Object { $_.Label }) -join " + "
$sw = [System.Diagnostics.Stopwatch]::StartNew()
$lastBytes = [int64]0
$lastTime = 0.0
$speedMBs = 0.0

while ($true) {
  $running = 0
  $dlBytes = [int64]0
  foreach ($j in $activeJobs) {
    foreach ($p in $j.Procs) {
      if (-not $p.HasExited) { $running++ }
    }
    foreach ($pf in $j.Parts) {
      if (Test-Path $pf) {
        try { $dlBytes += (Get-Item $pf).Length } catch {}
      }
    }
  }

  $now = $sw.Elapsed.TotalSeconds
  if (($now - $lastTime) -ge 0.25) {
    $dt = $now - $lastTime
    $db = $dlBytes - $lastBytes
    if ($dt -gt 0 -and $db -ge 0) {
      $inst = ($db / 1MB) / $dt
      $speedMBs = if ($speedMBs -le 0) { $inst } else { ($speedMBs * 0.6) + ($inst * 0.4) }
    }
    $lastBytes = $dlBytes
    $lastTime = $now
  }

  $pct = if ($totalExpected -gt 0) { [int][Math]::Min(99, [Math]::Floor(($dlBytes * 100.0) / $totalExpected)) } else { 50 }
  $dlMB = $dlBytes / 1MB
  $totMB = $totalExpected / 1MB
  $line1 = "Downloading $labels ($($Streams)x parallel CDN)..."
  $line2 = ("{0:N1} / {1:N1} MB  ({2}%)  -  {3:N2} MB/s" -f $dlMB, $totMB, $pct, $speedMBs)
  Write-ProgressState $pct $line1 $line2

  if ($running -eq 0) { break }
  Start-Sleep -Milliseconds 180
}

# Verify, merge & clean up
foreach ($j in $activeJobs) {
  $t = $j.Target
  $allOk = $true
  foreach ($p in $j.Procs) {
    if ($p.ExitCode -ne 0) { $allOk = $false }
  }
  $gotBytes = [int64]0
  foreach ($pf in $j.Parts) {
    if (-not (Test-Path $pf)) { $allOk = $false }
    else { $gotBytes += (Get-Item $pf).Length }
  }
  if ($j.Expected -gt 0 -and $gotBytes -ne $j.Expected) {
    $allOk = $false
  }

  if ($allOk) {
    try {
      Write-ProgressState 99 "Finishing download..." "Assembling $($t.Label)..."
      Merge-Parts $j.Parts $t.Dest
      $results[$t.Key] = "OK"
    } catch {
      $results[$t.Key] = "FAIL"
      $errors.Add("$($t.Label): $($_.Exception.Message)")
    }
  } else {
    $results[$t.Key] = "FAIL"
    $errors.Add("$($t.Label): download incomplete ($gotBytes / $($j.Expected) bytes)")
  }
  Cleanup-Parts $j.Parts
}

if ($errors.Count -gt 0) {
  $results["ERROR"] = ($errors -join "; ")
}
$results["DONE"] = "1"
Write-ProgressState 100 "Download complete" "$labels ready to install."
Write-Result $results
if ($errors.Count -gt 0) { exit 2 }
exit 0
