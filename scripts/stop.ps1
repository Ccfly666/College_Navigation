param(
    [switch]$KeepRedis
)
$ErrorActionPreference = 'SilentlyContinue'
$Root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$Runtime = Join-Path $Root 'runtime'
$pidFile = Join-Path $Runtime 'college-navigation.pid'

if (Test-Path -LiteralPath $pidFile) {
    $id = Get-Content -LiteralPath $pidFile | Select-Object -First 1
    if ($id) {
        $p = Get-Process -Id $id -ErrorAction SilentlyContinue
        if ($p) { Stop-Process -Id $id -Force }
    }
    Remove-Item -LiteralPath $pidFile -Force
}
Get-CimInstance Win32_Process -Filter "Name='javaw.exe' OR Name='java.exe'" | Where-Object {
    $_.CommandLine -and $_.CommandLine.Contains((Join-Path $Runtime 'College_Navigation.jar'))
} | ForEach-Object { Stop-Process -Id $_.ProcessId -Force }
if (!$KeepRedis) {
    $redisDir = (Join-Path $Runtime 'redis')
    Get-CimInstance Win32_Process -Filter "Name='redis-server.exe'" | Where-Object {
        $_.ExecutablePath -and $_.ExecutablePath.StartsWith($redisDir, [System.StringComparison]::OrdinalIgnoreCase)
    } | ForEach-Object { Stop-Process -Id $_.ProcessId -Force }
}
Write-Host 'College Navigation stopped.'
