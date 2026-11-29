$ErrorActionPreference = 'Continue'
$failed = $false

function Report([string]$Label, [bool]$Ok, [string]$Detail) {
    if ($Ok) { $state = 'OK' } else { $state = 'MISSING'; $script:failed = $true }
    Write-Host "[$state] $Label -- $Detail"
}

$javaOutput = & java --version 2>&1
$javaLine = ([string]($javaOutput | Select-Object -First 1)).Trim()
$javaMajor = 0
if ($javaLine -match 'version "([0-9]+)') { $javaMajor = [int]$Matches[1] }
elseif ($javaLine -match '^(?:openjdk|java)\s+([0-9]+)') { $javaMajor = [int]$Matches[1] }
Report 'Java 21' ($javaMajor -eq 21) $javaLine

$nodeLine = ([string](& node.exe --version 2>&1)).Trim()
$nodeMajor = 0
if ($nodeLine -match 'v?([0-9]+)') { $nodeMajor = [int]$Matches[1] }
Report 'Node.js 20+' ($nodeMajor -ge 20) $nodeLine

$npm = Get-Command npm.cmd -ErrorAction SilentlyContinue
if ($null -ne $npm) { $npmDetail = 'npm.cmd is available' } else { $npmDetail = 'Install Node.js with npm.cmd' }
Report 'npm' ($null -ne $npm) $npmDetail

$docker = Get-Command docker.exe -ErrorAction SilentlyContinue
$dockerReady = $false
$dockerDetail = 'Docker CLI not found'
if ($null -ne $docker) {
    & docker.exe info --format '{{.ServerVersion}}' *> $null
    $dockerReady = ($LASTEXITCODE -eq 0)
    if ($dockerReady) { $dockerDetail = 'Docker Engine is reachable' }
    else { $dockerDetail = 'Start Docker Desktop and wait for Engine startup' }
}
Report 'Docker Desktop / Engine' $dockerReady $dockerDetail
$envPath = Join-Path $PSScriptRoot '..\.env'
Report '.env file' (Test-Path $envPath) 'Copy .env.example to .env before starting dependencies'

function Test-PortAvailable([int]$Port) {
    $listener = $null
    try {
        $listener = New-Object System.Net.Sockets.TcpListener([System.Net.IPAddress]::Loopback, $Port)
        $listener.Start()
        return $true
    } catch {
        return $false
    } finally {
        if ($null -ne $listener) { $listener.Stop() }
    }
}

$apiPort = 8080
if (Test-Path $envPath) {
    $serverPortSetting = Get-Content $envPath | Where-Object { $_ -match '^\s*SERVER_PORT\s*=' } | Select-Object -Last 1
    if ($null -ne $serverPortSetting) {
        if ($serverPortSetting -match '^\s*SERVER_PORT\s*=\s*([0-9]{1,5})\s*$') {
            $candidatePort = [int]$Matches[1]
            if ($candidatePort -ge 1 -and $candidatePort -le 65535) {
                $apiPort = $candidatePort
            } else {
                Report 'SERVER_PORT' $false 'Use a port number between 1 and 65535 in .env'
            }
        } else {
            Report 'SERVER_PORT' $false 'Use a numeric SERVER_PORT value in .env'
        }
    }
}

foreach ($port in @(5173, 5432, 5672, 9000, 9001, 15672)) {
    $available = Test-PortAvailable $port
    if ($available) { $portDetail = 'available' }
    else { $portDetail = 'in use; identify the process before starting the stack' }
    Report "Port $port" $available $portDetail
}
$apiPortAvailable = Test-PortAvailable $apiPort
if ($apiPortAvailable) { $apiPortDetail = 'available' }
else { $apiPortDetail = 'in use; change SERVER_PORT or stop the process using it' }
Report "API port $apiPort" $apiPortAvailable $apiPortDetail

if ($failed) {
    Write-Host 'Setup check found requirements to resolve.'
    exit 1
}
Write-Host 'Setup check complete.'
