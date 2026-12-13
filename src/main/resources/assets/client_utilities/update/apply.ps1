# Swaps the mod jar after the game has exited. Started by the mod when you click "auto update".
# Arguments are passed separately (never pasted into code), so odd characters in paths are safe.
param(
  [Parameter(Mandatory = $true)][string]$Old,
  [Parameter(Mandatory = $true)][string]$Part,
  [Parameter(Mandatory = $true)][string]$New,
  [Parameter(Mandatory = $true)][int]$GamePid
)
$ErrorActionPreference = 'Stop'

# Jar files are locked while the game runs: wait for it to exit (at most ~9 hours; the cmdlet maxes out at 32767 s).
try { Wait-Process -Id $GamePid -Timeout 32000 -ErrorAction Stop } catch { }   # timeout or "already gone" both fall through to the check below
if (Get-Process -Id $GamePid -ErrorAction SilentlyContinue) { exit 3 }   # still running: do nothing
if (-not (Test-Path -LiteralPath $Part) -and -not (Test-Path -LiteralPath $New)) { exit 1 }

for ($i = 0; $i -lt 60; $i++) {
  try {
    # New jar first, so there is never a moment without the mod.
    if (($Part -ne $New) -and (Test-Path -LiteralPath $Part)) { Move-Item -LiteralPath $Part -Destination $New -Force }
    if (($Old -ne $New) -and (Test-Path -LiteralPath $Old)) { Remove-Item -LiteralPath $Old -Force }
    exit 0
  } catch { Start-Sleep -Milliseconds 500 }
}
exit 2
