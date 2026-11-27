$ErrorActionPreference = 'Stop'
$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
Set-Location $repoRoot
if (-not (Test-Path '.env')) {
    throw 'Missing .env. Copy .env.example to .env, then run this script again.'
}
& docker.exe compose up -d
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& docker.exe compose ps
