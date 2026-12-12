"""Ejecuta una corrida B3 con hey y conserva su salida original.

Requiere Python 3.11+, Docker Compose y hey v0.1.5. No escala servicios ni
modifica credenciales. La contraseña se solicita sin mostrarla.
"""

import argparse
import csv
from datetime import datetime
import getpass
import hashlib
import json
import math
import os
from pathlib import Path
import platform
import re
import shutil
import socket
import subprocess
import sys
import urllib.request
from urllib.parse import urlsplit

COLUMNAS = [
    "fecha_hora", "replicas", "repeticion", "total_solicitudes", "concurrencia",
    "latencia_media_ms", "p95_ms", "solicitudes_por_s", "errores_pct",
]


def analizar_salida(texto, total):
    """Lee el resumen estándar de hey sin alterar los datos originales."""
    def numero(patron):
        match = re.search(patron, texto, re.MULTILINE)
        if not match:
            raise ValueError("Salida hey incompleta o incompatible")
        valor = float(match.group(1))
        if not math.isfinite(valor) or valor < 0:
            raise ValueError("Métrica no válida")
        return valor

    codigos = {
        int(codigo): int(cantidad)
        for codigo, cantidad in re.findall(
            r"^\s*\[(\d{3})\]\s+(\d+)\s+responses\s*$", texto, re.MULTILINE
        )
    }
    errores_transporte = 0
    if "Error distribution:" in texto:
        seccion = texto.split("Error distribution:", 1)[1]
        errores_transporte = sum(
            int(n) for n in re.findall(r"^\s*\[(\d+)\]\s+", seccion, re.MULTILINE)
        )
    if sum(codigos.values()) + errores_transporte != total:
        raise ValueError("El conteo de respuestas y errores no coincide con la carga")
    return {
        "latencia_media_ms": numero(r"^\s*Average:\s+([0-9.]+)\s+secs") * 1000,
        "p95_ms": numero(r"^\s*95%% in\s+([0-9.]+)\s+secs") * 1000,
        "solicitudes_por_s": numero(r"^\s*Requests/sec:\s+([0-9.]+)"),
        "errores_pct": (total - codigos.get(200, 0)) * 100 / total,
    }


def ejecutar(args, cwd):
    return subprocess.check_output(args, cwd=cwd, text=True).strip()


def comprobar_servicios(compose, raiz, replicas):
    ids = ejecutar(compose + ["ps", "-q", "servicio-refuerzos"], raiz).split()
    if len(ids) != replicas:
        raise ValueError(f"Se esperaban {replicas} réplicas; se encontraron {len(ids)}")
    servicios = {}
    for servicio in (
        "servicio-refuerzos", "api-gateway", "balanceador-refuerzos",
        "postgres", "servicio-academico",
    ):
        contenedores = ejecutar(compose + ["ps", "-q", servicio], raiz).split()
        if not contenedores:
            raise ValueError(f"Servicio ausente: {servicio}")
        for contenedor in contenedores:
            obj = json.loads(ejecutar(["docker", "inspect", contenedor], raiz))[0]
            if obj["State"].get("Health", {}).get("Status") != "healthy":
                raise ValueError(f"Contenedor no saludable: {obj['Name']}")
            servicios[obj["Name"]] = {
                "imagen": obj["Image"],
                "redes": {
                    k: v["IPAddress"]
                    for k, v in obj["NetworkSettings"]["Networks"].items()
                },
            }
    limite = ejecutar(
        compose + ["exec", "-T", "api-gateway", "printenv", "SGRA_RATE_LIMIT_USUARIO"],
        raiz,
    )
    if limite != "10000":
        raise ValueError("B3 requiere SGRA_RATE_LIMIT_USUARIO=10000")
    return servicios


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--hey", required=True, help="Ruta al binario hey v0.1.5")
    parser.add_argument("--proyecto", default="sgra-pe-u2")
    parser.add_argument("--base-url", default="http://127.0.0.1:8080")
    parser.add_argument("--replicas", required=True, type=int, choices=[1, 3])
    parser.add_argument("--repeticion", required=True, type=int, choices=[1, 2, 3])
    parser.add_argument("--salida", type=Path, help="Por defecto: data/b3/")
    args = parser.parse_args()
    raiz = Path(__file__).resolve().parents[2]
    # El script se encuentra en experimentos/b3/, dos niveles bajo la raíz.
    base = urlsplit(args.base_url)
    if (base.scheme != "http" or base.hostname not in ("127.0.0.1", "localhost")
            or base.username or base.password or base.path not in ("", "/")
            or base.query or base.fragment):
        parser.error("Usar una URL HTTP local, sin credenciales ni ruta")
    hey = shutil.which(args.hey)
    if not hey:
        parser.error("No se encontró hey")
    salida = (args.salida or raiz / "data" / "b3").resolve()
    salida.mkdir(parents=True, exist_ok=True)
    crudos = salida / "crudos"
    crudos.mkdir(exist_ok=True)
    prefijo = f"r{args.replicas}-rep{args.repeticion}"
    if any(crudos.glob(prefijo + "-*")):
        parser.error("La corrida ya tiene archivos: no se sobrescriben")
    tabla = salida / "b3_carga.csv"
    if tabla.exists():
        with tabla.open(newline="", encoding="utf-8") as archivo:
            lector = csv.DictReader(archivo)
            if lector.fieldnames != COLUMNAS:
                parser.error("CSV existente con columnas incompatibles")
            for fila in lector:
                if (fila["replicas"] == str(args.replicas)
                        and fila["repeticion"] == str(args.repeticion)):
                    parser.error("La corrida ya está en el CSV")
    compose = [
        "docker", "compose", "-p", args.proyecto,
        "-f", "docker-compose.yml", "-f", "compose.escalado.yml",
    ]
    servicios = comprobar_servicios(compose, raiz, args.replicas)
    puerto = ejecutar(compose + ["port", "api-gateway", "8080"], raiz)
    if puerto != f"127.0.0.1:{base.port or 80}":
        parser.error("La URL no corresponde al puerto del Gateway del proyecto")
    password = getpass.getpass("Contraseña local de estudiante.demo: ")
    peticion = urllib.request.Request(
        args.base_url.rstrip("/") + "/api/v1/sesiones",
        data=json.dumps({
            "usuario": "estudiante.demo", "contrasena": password,
        }).encode(),
        headers={"Content-Type": "application/json"},
    )
    with urllib.request.urlopen(peticion, timeout=10) as respuesta:
        token = json.load(respuesta)["accessToken"]
    del password, peticion
    url = args.base_url.rstrip("/") + "/api/v1/solicitudes"
    for _ in range(30):
        peticion = urllib.request.Request(url, headers={"Authorization": "Bearer " + token})
        with urllib.request.urlopen(peticion, timeout=10) as respuesta:
            if respuesta.status != 200:
                raise ValueError("Falló el calentamiento")
            respuesta.read()
    fecha = datetime.now().astimezone().isoformat(timespec="microseconds")
    metadatos = {
        "fecha_hora": fecha, "replicas": args.replicas,
        "repeticion": args.repeticion, "total_solicitudes": 500,
        "concurrencia": 20, "calentamiento_solicitudes": 30,
        "endpoint": url, "limite_usuario": 10000,
        "usuario_sistema": getpass.getuser(), "maquina": socket.gethostname(),
        "sistema": platform.platform(), "python": platform.python_version(),
        "cpu_logicas": os.cpu_count(),
        "memoria_total_bytes": (
            os.sysconf("SC_PHYS_PAGES") * os.sysconf("SC_PAGE_SIZE")
        ),
        "hey_sha256": hashlib.sha256(Path(hey).read_bytes()).hexdigest(),
        "script_sha256": hashlib.sha256(Path(__file__).read_bytes()).hexdigest(),
        "docker": ejecutar(["docker", "version", "--format", "{{.Server.Version}}"], raiz),
        "compose": ejecutar(["docker", "compose", "version", "--short"], raiz),
        "contenedores": servicios,
        "archivos_sha256": {
            str(ruta): hashlib.sha256((raiz / ruta).read_bytes()).hexdigest()
            for ruta in (
                Path("docker-compose.yml"), Path("compose.escalado.yml"),
                Path("docker/nginx/refuerzos.conf"),
            )
        },
        "contenedores_activos": ejecutar(
            ["docker", "ps", "--format", "{{.Names}} {{.Image}}"], raiz
        ).splitlines(),
    }
    try:
        metadatos["revision_git"] = ejecutar(["git", "rev-parse", "HEAD"], raiz)
        metadatos["estado_git"] = ejecutar(["git", "status", "--porcelain"], raiz)
    except subprocess.CalledProcessError:
        metadatos["revision_git"] = "no disponible"
    (crudos / f"{prefijo}-entorno.json").write_text(
        json.dumps(metadatos, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )
    comando = [
        hey, "-n", "500", "-c", "20", "-t", "10",
        "-disable-redirects",
        "-H", "Authorization: Bearer " + token, url,
    ]
    # El token no se imprime ni se guarda. hey lo recibe como argumento local.
    with (crudos / f"{prefijo}-hey.txt").open("xb") as stdout, (
        crudos / f"{prefijo}-stderr.txt"
    ).open("xb") as stderr:
        resultado = subprocess.run(comando, stdout=stdout, stderr=stderr)
    with (crudos / f"{prefijo}-nginx.txt").open("xb") as archivo:
        subprocess.run(
            compose + [
                "logs", "--no-color", "--since", fecha, "balanceador-refuerzos",
            ],
            cwd=raiz, stdout=archivo, stderr=subprocess.STDOUT, check=True,
        )
    if resultado.returncode:
        raise ValueError("hey falló; los crudos se conservan, no se añade resumen")
    texto = (crudos / f"{prefijo}-hey.txt").read_text(encoding="utf-8")
    metricas = analizar_salida(texto, 500)
    fila = {
        "fecha_hora": fecha, "replicas": args.replicas,
        "repeticion": args.repeticion, "total_solicitudes": 500,
        "concurrencia": 20, **metricas,
    }
    nueva = not tabla.exists()
    with tabla.open("a", newline="", encoding="utf-8") as archivo:
        escritor = csv.DictWriter(archivo, fieldnames=COLUMNAS)
        if nueva:
            escritor.writeheader()
        escritor.writerow(fila)
    print(texto)
    print("Resumen registrado:", json.dumps(fila, ensure_ascii=False))
    if metricas["errores_pct"]:
        print("ADVERTENCIA: hubo errores; conservarlos y analizarlos.", file=sys.stderr)


if __name__ == "__main__":
    try:
        main()
    except (ValueError, OSError, subprocess.CalledProcessError) as error:
        # No imprimir excepciones de subprocess con argumentos que pudieran contener JWT.
        print("No se completó la corrida:", type(error).__name__, file=sys.stderr)
        sys.exit(1)
