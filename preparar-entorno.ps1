# Compatible con Windows PowerShell 5.1 y PowerShell 7.
$ErrorActionPreference = "Stop"

$origen = Join-Path $PSScriptRoot ".env.example"
$destino = Join-Path $PSScriptRoot ".env"

if (Test-Path $destino) {
    throw "El archivo .env ya existe. No se modificara."
}

$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()

function New-Bytes([int]$cantidad) {
    $bytes = New-Object byte[] $cantidad
    $rng.GetBytes($bytes)
    return ,$bytes
}

$lineas = foreach ($linea in Get-Content $origen) {
    if ($linea -match '^(SGRA_JWT_SECRET|SGRA_INTERNO_JWT_SECRET)=') {
        "$($Matches[1])=$([Convert]::ToBase64String((New-Bytes 32)))"
    }
    elseif ($linea -match '^([A-Z_]+)=CAMBIAR_.*$') {
        "$($Matches[1])=$([BitConverter]::ToString((New-Bytes 24)).Replace('-', ''))"
    }
    else {
        $linea
    }
}

[System.IO.File]::WriteAllLines($destino, [string[]]$lineas)
Write-Host "Archivo .env generado correctamente."