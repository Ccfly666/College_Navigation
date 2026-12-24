param(
    [switch]$SkipRedis
)
$ErrorActionPreference = 'Stop'
$Root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$Runtime = Join-Path $Root 'runtime'
$Logs = Join-Path $Runtime 'logs'
New-Item -ItemType Directory -Force -Path $Logs, (Join-Path $Runtime 'output') | Out-Null

$Jar = Join-Path $Runtime 'College_Navigation.jar'
if (!(Test-Path -LiteralPath $Jar)) { throw "Missing runtime JAR: $Jar" }

$redisCli = Join-Path $Runtime 'redis\redis-cli.exe'
$redisServer = Join-Path $Runtime 'redis\redis-server.exe'
$redisConf = Join-Path $Runtime 'redis\local.conf'
if (!$SkipRedis -and (Test-Path -LiteralPath $redisServer)) {
    $pong = ''
    if (Test-Path -LiteralPath $redisCli) {
        try { $pong = (& $redisCli -p 6389 ping 2>$null) } catch { $pong = '' }
    }
    if ($pong -ne 'PONG') {
        Start-Process -FilePath $redisServer -ArgumentList 'local.conf' -WorkingDirectory (Join-Path $Runtime 'redis') -WindowStyle Hidden | Out-Null
        Start-Sleep -Seconds 1
        if (Test-Path -LiteralPath $redisCli) {
            $pong = (& $redisCli -p 6389 ping 2>$null)
            if ($pong -ne 'PONG') { throw 'Local Redis failed to start on 6389' }
        }
    }
}

$listening = Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue
if ($listening) {
    Write-Host 'Port 8080 is already in use; College Navigation appears to be running.'
    exit 0
}
$pidFile = Join-Path $Runtime 'college-navigation.pid'
if (Test-Path -LiteralPath $pidFile) {
    $old = (Get-Content -LiteralPath $pidFile -ErrorAction SilentlyContinue | Select-Object -First 1)
    if ($old -and (Get-Process -Id $old -ErrorAction SilentlyContinue)) {
        Write-Host "College Navigation already running (PID $old)"
        exit 0
    }
}

$java = 'D:\jdk\jdk-1.8\bin\javaw.exe'
if (!(Test-Path -LiteralPath $java)) { $java = 'java' }
$args = @(
    '-jar', $Jar,
    "--college.home=$Root",
    '--spring.profiles.active=dev',
    '--server.address=127.0.0.1',
    '--server.port=8080'
)
$proc = Start-Process -FilePath $java -ArgumentList $args -WorkingDirectory $Root -WindowStyle Hidden -PassThru
Set-Content -LiteralPath $pidFile -Value $proc.Id -Encoding ascii
Write-Host "College Navigation started (PID $($proc.Id)); http://127.0.0.1:8080/CN_Web/HTML/Login.html"
