# Carga schema.sql, data.sql y grants.sql en un contenedor MySQL existente.
# Uso: .\scripts\db-load.ps1 [-Container jardineria-mysql] [-RootPassword password]
param(
    [string]$Container = "jardineria-mysql",
    [string]$RootPassword = "password"
)
$ErrorActionPreference = "Stop"
$dir = Join-Path $PSScriptRoot "..\db"
foreach ($f in "schema", "data", "grants") {
    Write-Host ">> Ejecutando $f.sql en $Container"
    Get-Content -Raw -Encoding utf8 (Join-Path $dir "$f.sql") |
        docker exec -i $Container mysql --default-character-set=utf8mb4 -uroot "-p$RootPassword"
}
Write-Host "OK: base de datos 'sica' lista."
