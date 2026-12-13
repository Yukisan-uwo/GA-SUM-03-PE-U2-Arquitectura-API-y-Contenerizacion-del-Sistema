# Generacion de credenciales locales para SGRA PE-U2.
$ErrorActionPreference = "Stop"

$origen = Join-Path $PSScriptRoot ".env.example"
$destino = Join-Path $PSScriptRoot ".env"

if (Test-Path $destino) {
    throw "El archivo .env ya existe. No se modificara."
}

$lineas = foreach ($linea in Get-Content $origen) {

    if ($linea -match '^(SGRA_JWT_SECRET|SGRA_INTERNO_JWT_SECRET)=') {

        $nombre = $Matches[1]
        $clave = [Convert]::ToBase64String(
            [System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32)
        )

        "$nombre=$clave"
    }
    elseif ($linea -match '^([A-Z_]+)=CAMBIAR_.*$') {

        $nombre = $Matches[1]
        $clave = [Convert]::ToHexString(
            [System.Security.Cryptography.RandomNumberGenerator]::GetBytes(24)
        )

        "$nombre=$clave"
    }
    else {
        $linea
    }
}

$lineas | Set-Content $destino -Encoding utf8NoBOM

Write-Host "Archivo .env generado correctamente."
Write-Host "Las credenciales son locales y no deben subirse a Git."