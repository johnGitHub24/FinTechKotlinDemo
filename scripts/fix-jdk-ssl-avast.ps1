# Import Avast Web Shield root into JDK cacerts (when Windows-ROOT in gradle.properties is not enough)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\env.ps1"

$keytool = Join-Path $env:JAVA_HOME 'bin\keytool.exe'
$cacerts = Join-Path $env:JAVA_HOME 'lib\security\cacerts'
$alias = 'avast-web-shield-root'
$certFile = Join-Path $env:TEMP 'avast-gradle-intercept.crt'

Write-Host 'Exporting TLS cert chain from repo.maven.apache.org...' -ForegroundColor Cyan
& $keytool -printcert -rfc -sslserver repo.maven.apache.org:443 | Out-File -FilePath $certFile -Encoding ascii

Write-Host "Importing into JDK cacerts (alias: $alias)..." -ForegroundColor Cyan
& $keytool -delete -alias $alias -keystore $cacerts -storepass changeit -noprompt 2>$null
& $keytool -importcert -trustcacerts -alias $alias -file $certFile -keystore $cacerts -storepass changeit -noprompt

Write-Host 'Done. Retry: .\scripts\check.ps1' -ForegroundColor Green
