param(
    [ValidateRange(1, 20)]
    [int]$Repeticiones = 3,

    [string]$Salida = "",

    [switch]$Validar
)

$ErrorActionPreference = "Stop"
$PSNativeCommandUseErrorActionPreference = $false

$raiz = (Resolve-Path (Join-Path $PSScriptRoot "../..")).Path
$origen = Join-Path $raiz "src/servicio-refuerzos"
$cultura = [System.Globalization.CultureInfo]::InvariantCulture
$sesion = [Guid]::NewGuid().ToString("N").Substring(0, 8)

function Formato-Decimal {
    param([double]$Valor)

    return $Valor.ToString("0.000", $cultura)
}

function Docker-Texto {
    param([string[]]$Argumentos)

    $resultado = & docker @Argumentos

    if ($LASTEXITCODE -ne 0) {
        throw "Fallo docker: $($Argumentos -join ' ')"
    }

    return ($resultado -join "`n").Trim()
}

function Docker-Medido {
    param(
        [string[]]$Argumentos,
        [string]$Log
    )

    $reloj = [System.Diagnostics.Stopwatch]::StartNew()

    & docker @Argumentos 2>&1 |
        Tee-Object -FilePath $Log |
        Out-Host

    $codigo = $LASTEXITCODE
    $reloj.Stop()

    if ($codigo -ne 0) {
        throw "Fallo docker. Revisar $Log"
    }

    return $reloj.Elapsed.TotalSeconds
}

function Convertir-FechaDocker {
    param([string]$Valor)

    $fecha = $Valor.Trim('"') `
        -replace '(\.\d{7})\d+(?=Z|[+-])', '$1'

    return [DateTimeOffset]::Parse($fecha, $cultura)
}

function Medir-Arranque {
    param(
        [string]$Imagen,
        [string]$Nombre,
        [string]$Prefijo
    )

    $env:B1_IMAGEN = $Imagen

    try {
        $null = Docker-Medido -Argumentos @(
            "compose",
            "-f", "docker-compose.yml",
            "-f", "experimentos/b1/compose.b1.yml",
            "run", "-d", "--no-deps", "--pull", "never",
            "--name", $Nombre,
            "servicio-refuerzos"
        ) -Log "$Prefijo-arranque.txt"

        $reloj = [System.Diagnostics.Stopwatch]::StartNew()

        $formato = '{{.State.StartedAt}}|{{.State.Health.Status}}|{{range .State.Health.Log}}{{if eq .ExitCode 0}}{{json .End}};{{end}}{{end}}'

        while ($reloj.Elapsed.TotalSeconds -lt 120) {

            $estado = Docker-Texto -Argumentos @(
                "inspect", "--format", $formato, $Nombre
            )

            $partes = $estado -split '\|', 3

            if ($partes[1] -eq "healthy" -and $partes[2]) {

                $primerExito = ($partes[2] -split ';')[0]

                $inicio = Convertir-FechaDocker $partes[0]
                $fin = Convertir-FechaDocker $primerExito

                $segundos = ($fin - $inicio).TotalSeconds

                $estado | Set-Content "$Prefijo-health.txt" `
                    -Encoding utf8

                Write-Host "Contenedor healthy: $segundos s"

                return $segundos
            }

            Start-Sleep -Seconds 1
        }

        throw "El contenedor no alcanzo healthy en 120 s"
    }
    finally {
        & docker rm -f $Nombre 2>$null | Out-Null

        Remove-Item Env:B1_IMAGEN `
            -ErrorAction SilentlyContinue
    }
}

Push-Location $raiz

$contexto = Join-Path ([System.IO.Path]::GetTempPath()) `
    "sgra-b1-$sesion"

try {

    # Comprobaciones previas

    $archivos = @(
        "Dockerfile",
        "Dockerfile.single-stage",
        ".dockerignore",
        "pom.xml",
        "mvnw",
        ".mvn",
        "src"
    )

    foreach ($archivo in $archivos) {
        if (-not (Test-Path (Join-Path $origen $archivo))) {
            throw "Falta el archivo o directorio: $archivo"
        }
    }

    $bases = Select-String `
        -Path (Join-Path $origen "Dockerfile"),
              (Join-Path $origen "Dockerfile.single-stage") `
        -Pattern '^FROM '

    foreach ($base in $bases) {
        if ($base.Line -notmatch '@sha256:[a-f0-9]{64}') {
            throw "Imagen base sin digest: $($base.Line)"
        }
    }

    & docker compose config --quiet

    if ($LASTEXITCODE -ne 0) {
        throw "Configuracion Compose invalida"
    }

    if ($Validar) {
        Write-Host "Archivos y configuracion B1 correctos."
        return
    }

    foreach ($servicio in @("postgres", "servicio-academico")) {

        $id = Docker-Texto -Argumentos @(
            "compose", "ps", "-q", $servicio
        )

        if (-not $id) {
            throw "$servicio no se encuentra activo"
        }

        $salud = Docker-Texto -Argumentos @(
            "inspect",
            "--format", "{{.State.Health.Status}}",
            $id
        )

        if ($salud -ne "healthy") {
            throw "$servicio debe estar en healthy"
        }
    }

    # Preparacion de los archivos de salida

    if ([string]::IsNullOrWhiteSpace($Salida)) {
        $Salida = Join-Path $raiz "data/b1"
    }

    $csv = Join-Path $Salida "b1_imagenes.csv"
    $crudos = Join-Path $Salida "crudos"

    if ((Test-Path $csv) -or (Test-Path $crudos)) {
        throw "Ya existen resultados. Utilizar otra ruta con -Salida."
    }

    New-Item -ItemType Directory -Path $crudos `
        -Force | Out-Null

    # Registro del entorno experimental

    @(
        "Fecha: $([DateTimeOffset]::Now.ToString('yyyy-MM-ddTHH:mm:sszzz'))"
        "Usuario: $(whoami)"
        "Equipo: $(hostname)"
        "Commit: $(git rev-parse HEAD)"
        "Repeticiones por variante: $Repeticiones"
        "Docker: $(Docker-Texto -Argumentos @('version', '--format', '{{.Server.Version}}'))"
        "Recursos Docker: $(Docker-Texto -Argumentos @('info', '--format', '{{.NCPU}} CPU; {{.MemTotal}} bytes RAM'))"
        ""
        "Imagenes base:"
        ($bases | ForEach-Object { $_.Line })
    ) | Set-Content (Join-Path $crudos "entorno.txt") `
        -Encoding utf8

    # Copia temporal del contexto de construccion

    New-Item -ItemType Directory -Path $contexto `
        -Force | Out-Null

    foreach ($archivo in $archivos) {
        Copy-Item `
            -LiteralPath (Join-Path $origen $archivo) `
            -Destination $contexto `
            -Recurse -Force
    }

    $fuente = Join-Path $contexto `
        "src/main/java/com/sgra/refuerzos/ServicioRefuerzosApplication.java"

    $original = [System.IO.File]::ReadAllBytes($fuente)

    $variantes = @{
        una_etapa = @{
            Archivo = "Dockerfile.single-stage"
            Imagen = "sgra/refuerzos-b1:una-etapa"
        }
        multietapa = @{
            Archivo = "Dockerfile"
            Imagen = "sgra/refuerzos-b1:multietapa"
        }
    }

    # Ejecucion de las corridas experimentales

    for ($rep = 1; $rep -le $Repeticiones; $rep++) {

        if ($rep % 2 -eq 1) {
            $orden = @("una_etapa", "multietapa")
        }
        else {
            $orden = @("multietapa", "una_etapa")
        }

        foreach ($variante in $orden) {

            $fecha = [DateTimeOffset]::Now.ToString(
                "yyyy-MM-ddTHH:mm:sszzz"
            )

            $config = $variantes[$variante]
            $imagen = $config.Imagen

            $dockerfile = Join-Path $contexto $config.Archivo

            $prefijo = Join-Path $crudos "$variante-$rep"

            $nombre = "b1-$sesion-$variante-$rep"

            Write-Host "`n=================================="
            Write-Host "Variante: $variante"
            Write-Host "Repeticion: $rep/$Repeticiones"
            Write-Host "=================================="

            # Restaurar el codigo original

            [System.IO.File]::WriteAllBytes(
                $fuente, $original
            )

            # Construccion sin cache

            $sinCache = Docker-Medido -Argumentos @(
                "build",
                "--no-cache",
                "--progress=plain",
                "-t", $imagen,
                "-f", $dockerfile,
                $contexto
            ) -Log "$prefijo-sin-cache.txt"

            # Modificar una linea sin cambiar la funcionalidad

            $salto = ""

            if ($original[-1] -ne 10) {
                $salto = "`n"
            }

            [System.IO.File]::AppendAllText(
                $fuente,
                "$salto// B1: $sesion $variante repeticion $rep`n",
                [System.Text.UTF8Encoding]::new($false)
            )

            # Construccion con cache

            $conCache = Docker-Medido -Argumentos @(
                "build",
                "--progress=plain",
                "-t", $imagen,
                "-f", $dockerfile,
                $contexto
            ) -Log "$prefijo-con-cache.txt"

            # Medir el tamano de la imagen

            $bytes = [long](Docker-Texto -Argumentos @(
                "image", "inspect", $imagen,
                "--format", "{{.Size}}"
            ))

            $tamanoMb = $bytes / 1000000

            # Medir el arranque

            $arranque = Medir-Arranque `
                -Imagen $imagen `
                -Nombre $nombre `
                -Prefijo $prefijo

            # Guardar la repeticion directamente en el CSV

            $fila = [PSCustomObject][ordered]@{
                fecha_hora = $fecha
                variante = $variante
                repeticion = $rep
                build_sin_cache_s = (Formato-Decimal $sinCache)
                build_con_cache_s = (Formato-Decimal $conCache)
                tamano_imagen_mb = (Formato-Decimal $tamanoMb)
                arranque_healthy_s = (Formato-Decimal $arranque)
            }

            $fila | Export-Csv `
                -Path $csv `
                -Delimiter ',' `
                -Encoding utf8 `
                -NoTypeInformation `
                -Append

            $fila | Format-List | Out-Host

            Write-Host "Repeticion registrada correctamente."
        }
    }

    Write-Host "`n=== EXPERIMENTO FINALIZADO ==="

    Import-Csv $csv | Format-Table -AutoSize

    Write-Host "CSV: $csv"
    Write-Host "Registros originales: $crudos"
}
finally {

    if (Test-Path $contexto) {
        Remove-Item $contexto -Recurse -Force
    }

    Remove-Item Env:B1_IMAGEN `
        -ErrorAction SilentlyContinue

    Pop-Location
}