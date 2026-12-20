$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path -Parent $PSScriptRoot
$MockScript = Join-Path $RepoRoot "official-pack\prism-capstone-main\scripts\mock_provider.py"

if (-not (Test-Path $MockScript)) {
    throw "Mock provider script not found: $MockScript"
}

Start-Process powershell -ArgumentList @(
    "-NoExit", "-Command",
    "python `"$MockScript`" --port 9001 --name alpha"
)

Start-Process powershell -ArgumentList @(
    "-NoExit", "-Command",
    "python `"$MockScript`" --port 9002 --name beta"
)

Write-Host "Started alpha on http://localhost:9001 and beta on http://localhost:9002" -ForegroundColor Green
