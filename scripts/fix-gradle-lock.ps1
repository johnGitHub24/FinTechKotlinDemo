# 修復 Gradle 快取鎖定（journal / daemon registry / detachedConfiguration 卡住）
# 用法：先關 IntelliJ 或停掉 Run，再執行本腳本，然後 .\scripts\fix-intellij-run.ps1 或 check.ps1

$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)

Write-Host 'Stopping Java / Gradle...' -ForegroundColor Cyan
Get-Process java -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
Start-Sleep -Seconds 3

if (Test-Path '.\gradlew.bat') {
    $prevEap = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    & cmd /c ".\gradlew.bat --stop" 2>&1 | Out-Null
    $ErrorActionPreference = $prevEap
}
Start-Sleep -Seconds 3

$gradleUserHome = if ($env:GRADLE_USER_HOME) { $env:GRADLE_USER_HOME } else { Join-Path $env:USERPROFILE '.gradle' }
$lockPatterns = @(
    (Join-Path $gradleUserHome 'caches\journal-1\journal-1.lock'),
    (Join-Path $gradleUserHome 'daemon\*\registry.bin.lock'),
    (Join-Path $gradleUserHome 'caches\*\fileHashes\fileHashes.lock')
)
foreach ($pattern in $lockPatterns) {
    Get-ChildItem -Path $pattern -ErrorAction SilentlyContinue | ForEach-Object {
        Write-Host "Removing stale lock: $($_.FullName)" -ForegroundColor Yellow
        Remove-Item -LiteralPath $_.FullName -Force -ErrorAction SilentlyContinue
    }
}

$projectGradle = Join-Path (Get-Location) '.gradle'
if (Test-Path -LiteralPath $projectGradle) {
    Write-Host 'Removing project .gradle cache...' -ForegroundColor Yellow
    Remove-Item -LiteralPath $projectGradle -Recurse -Force -ErrorAction SilentlyContinue
}

Write-Host 'Done. Next: .\scripts\fix-intellij-run.ps1  (IntelliJ 請先關閉)' -ForegroundColor Green
