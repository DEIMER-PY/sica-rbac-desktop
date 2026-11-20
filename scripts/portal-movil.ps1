# Inicia el portal móvil OPCIONAL (formulario para celulares). Requiere la BD 'sica' cargada.
# Uso: .\scripts\portal-movil.ps1 [-Url https://xxxx.trycloudflare.com]
param([string]$Url = "")
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")
.\mvnw.cmd -q -B compile dependency:build-classpath "-Dmdep.outputFile=target/runtime-cp.txt" "-Dmdep.includeScope=runtime"
$cp = "target/classes;" + (Get-Content target/runtime-cp.txt -Raw).Trim()
$props = @()
if ($Url) { $props += "-Dsica.gateway.public-url=$Url" }
java @props -cp $cp com.acme.sica.gateway.GatewayApp
