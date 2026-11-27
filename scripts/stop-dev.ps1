$ErrorActionPreference = 'Stop'
$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
Set-Location $repoRoot
& docker.exe compose down
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
