# FinTechKotlinDemo — verification entry (portable; Windows)
# Pure: gradlew check（unit + integration）。行為對齊 FinTechDemo。

. "$PSScriptRoot\env.ps1"
Set-Location (Split-Path $PSScriptRoot -Parent)

$gradlew = if (Test-Path '.\gradlew.bat') { '.\gradlew.bat' } elseif (Test-Path '.\gradlew') { '.\gradlew' } else { $null }
if (-not $gradlew) { Write-Error 'gradlew not found' }

& $gradlew check --console=plain
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host 'FinTechKotlinDemo check OK' -ForegroundColor Green
