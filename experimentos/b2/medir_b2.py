"""Mide la caída de PostgreSQL y el reinicio automático de Refuerzos."""

import argparse
import csv
from datetime import datetime
from getpass import getpass
import json
from pathlib import Path
import subprocess
import time
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen


RAIZ = Path(__file__).resolve().parents[2]
REFUERZOS = "servicio-refuerzos"
REPETICIONES = 5
ESPERA_BD_S = 60
PLAZO_S = 120
INTERVALO_S = 1
TIMEOUT_HTTP_S = 5
COLUMNAS_CAIDA = (
    "fecha_hora", "repeticion", "endpoint", "codigo_http", "mensaje_error",
    "estado_healthcheck",
)
COLUMNAS_REINICIO = (
    "fecha_hora", "repeticion", "contenedor", "tiempo_recuperacion_s",
)


def ahora():
    return datetime.now().astimezone().isoformat(timespec="seconds")


def docker(*argumentos, timeout=30):
    resultado = subprocess.run(
        ["docker", *argumentos], cwd=RAIZ, capture_output=True, text=True,
        encoding="utf-8", errors="replace", timeout=timeout,
    )
    if resultado.returncode:
        raise RuntimeError(f"docker {' '.join(argumentos)}: {resultado.stderr.strip()}")
    return resultado.stdout.strip()


def contenedor(servicio):
    ids = docker("compose", "ps", "-q", servicio).splitlines()
    if len(ids) != 1:
        raise RuntimeError(f"B2 requiere un contenedor activo de {servicio}.")
    return ids[0]


def estado(contenedor_id):
    formato = "{{.State.Status}}|{{if .State.Health}}{{.State.Health.Status}}{{end}}|{{.RestartCount}}"
    proceso, salud, reinicios = docker("inspect", "--format", formato, contenedor_id).split("|")
    return proceso, salud, int(reinicios)


def peticion(url, *, token=None, cuerpo=None):
    cabeceras = {"Accept": "application/json"}
    if token is not None:
        cabeceras["Authorization"] = f"Bearer {token}"
    if cuerpo is not None:
        cabeceras["Content-Type"] = "application/json"
        cuerpo = json.dumps(cuerpo).encode("utf-8")
    solicitud = Request(url, data=cuerpo, headers=cabeceras)
    try:
        with urlopen(solicitud, timeout=TIMEOUT_HTTP_S) as respuesta:
            return respuesta.status, respuesta.read().decode("utf-8", errors="replace")
    except HTTPError as error:
        with error:
            try:
                return error.code, error.read().decode("utf-8", errors="replace")
            except TimeoutError:
                return error.code, "Tiempo agotado al leer el cuerpo de la respuesta"
    except (URLError, TimeoutError) as error:
        return None, str(error)


def contrasena_compose():
    configuracion = json.loads(docker("compose", "config", "--format", "json"))
    return configuracion["services"]["api-gateway"]["environment"]["SGRA_DEMO_PASSWORD"]


def autenticar(base_url, usuario, contrasena):
    codigo, cuerpo = peticion(
        f"{base_url}/api/v1/sesiones",
        cuerpo={"usuario": usuario, "contrasena": contrasena},
    )
    if codigo != 200:
        raise RuntimeError(f"El inicio de sesión respondió {codigo or 'sin HTTP'}.")
    return json.loads(cuerpo)["accessToken"]


def comprobar_base(url, token, postgres_id, refuerzos_id):
    if any(estado(c)[0:2] != ("running", "healthy") for c in (postgres_id, refuerzos_id)):
        raise RuntimeError("PostgreSQL y Refuerzos deben estar en healthy antes de medir.")
    codigo, _ = peticion(url, token=token)
    if codigo != 200:
        raise RuntimeError(f"La consulta inicial respondió {codigo or 'sin HTTP'}. Revisa el ID y la cuenta.")
    print(f"{ahora()} referencia HTTP 200", flush=True)


def esperar_recuperacion(url, token, postgres_id, refuerzos_id, inicio, reinicios_minimos):
    while time.monotonic() - inicio < PLAZO_S:
        proceso, salud, reinicios = estado(refuerzos_id)
        if reinicios >= reinicios_minimos and (proceso, salud) == ("running", "healthy"):
            if estado(postgres_id)[0:2] == ("running", "healthy"):
                codigo, _ = peticion(url, token=token)
                segundos = time.monotonic() - inicio
                if codigo == 200 and segundos <= PLAZO_S:
                    return segundos, reinicios
        time.sleep(INTERVALO_S)
    raise RuntimeError(f"No se comprobó la recuperación dentro de {PLAZO_S} s.")


def medir_caida(url, token, postgres_id, refuerzos_id, numero, salida):
    try:
        docker("compose", "stop", "postgres", timeout=45)
        print(f"{ahora()} corrida {numero}: PostgreSQL detenido", flush=True)
        time.sleep(ESPERA_BD_S)
        fecha = ahora()
        codigo, cuerpo = peticion(url, token=token)
        proceso, salud, _ = estado(refuerzos_id)
        salud = salud if proceso == "running" and salud else proceso
        mensaje = cuerpo if codigo is None or codigo >= 400 else ""
        salida.writerow((fecha, numero, url, codigo, mensaje, salud))
        print(f"{fecha} HTTP {codigo or 'sin respuesta'}; Refuerzos {salud}", flush=True)
        if mensaje:
            print(mensaje, flush=True)
    finally:
        docker("compose", "start", "postgres")
    esperar_recuperacion(url, token, postgres_id, refuerzos_id, time.monotonic(), 0)
    print(f"{ahora()} PostgreSQL restaurado y consulta HTTP 200", flush=True)


def medir_reinicio(url, token, postgres_id, refuerzos_id, numero, salida):
    _, _, reinicios_antes = estado(refuerzos_id)
    fecha = ahora()
    desde = str(int(time.time()))
    inicio = time.monotonic()
    print(f"{fecha} corrida {numero}: SIGTERM a Java, RestartCount={reinicios_antes}", flush=True)
    try:
        docker("compose", "exec", "-T", REFUERZOS, "sh", "-c", "kill -TERM 1")
    except RuntimeError as error:
        # El proceso de exec puede cerrarse junto con el contenedor.
        print(error, flush=True)

    try:
        segundos, reinicios = esperar_recuperacion(
            url, token, postgres_id, refuerzos_id, inicio, reinicios_antes + 1,
        )
    except (RuntimeError, subprocess.TimeoutExpired, KeyboardInterrupt):
        if estado(refuerzos_id)[0] in ("created", "exited", "dead"):
            docker("compose", "start", REFUERZOS)
        raise

    salida.writerow((fecha, numero, REFUERZOS, f"{segundos:.3f}"))
    print(f"{ahora()} HTTP 200, healthy, RestartCount={reinicios}, {segundos:.3f} s", flush=True)
    eventos = docker(
        "events", "--since", desde, "--until", str(int(time.time()) + 1),
        "--filter", f"container={refuerzos_id}", "--filter", "event=die",
        "--filter", "event=start", "--format", "{{.TimeNano}} {{.Action}}", timeout=10,
    )
    if eventos:
        print(eventos, flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--solicitud-id", type=int, required=True)
    parser.add_argument("--puerto", type=int, default=18080)
    parser.add_argument("--usuario", default="estudiante.demo")
    parser.add_argument("--desde-compose", action="store_true", help="Usa la clave de estudiante.demo configurada en Compose.")
    parser.add_argument("--solo-base", action="store_true", help="Solo comprueba salud y HTTP 200.")
    parser.add_argument("--salida", type=Path, default=RAIZ / "data" / "b2")
    args = parser.parse_args()
    if args.solicitud_id < 1 or not 1 <= args.puerto <= 65535:
        parser.error("El ID debe ser positivo y el puerto debe estar entre 1 y 65535.")
    if args.desde_compose and args.usuario != "estudiante.demo":
        parser.error("--desde-compose se usa con estudiante.demo.")

    base_url = f"http://127.0.0.1:{args.puerto}"
    url = f"{base_url}/api/v1/solicitudes/{args.solicitud_id}"
    try:
        postgres_id = contenedor("postgres")
        refuerzos_id = contenedor(REFUERZOS)
        contrasena = contrasena_compose() if args.desde_compose else getpass("Contraseña de la cuenta demo: ")
        token = autenticar(base_url, args.usuario, contrasena)
        comprobar_base(url, token, postgres_id, refuerzos_id)
        if args.solo_base:
            return

        ruta_caida = args.salida / "b2_caida_bd.csv"
        ruta_reinicio = args.salida / "b2_reinicio.csv"
        if ruta_caida.exists() or ruta_reinicio.exists():
            raise RuntimeError("Ya existen CSV. Indica otra carpeta con --salida para conservarlos.")
        args.salida.mkdir(parents=True, exist_ok=True)
        with ruta_caida.open("x", newline="", encoding="utf-8") as caida, \
                ruta_reinicio.open("x", newline="", encoding="utf-8") as reinicio:
            salida_caida = csv.writer(caida)
            salida_reinicio = csv.writer(reinicio)
            salida_caida.writerow(COLUMNAS_CAIDA)
            salida_reinicio.writerow(COLUMNAS_REINICIO)
            for numero in range(1, REPETICIONES + 1):
                if numero > 1:
                    token = autenticar(base_url, args.usuario, contrasena)
                medir_caida(url, token, postgres_id, refuerzos_id, numero, salida_caida)
                caida.flush()
                medir_reinicio(url, token, postgres_id, refuerzos_id, numero, salida_reinicio)
                reinicio.flush()
        print(f"CSV guardados en {args.salida.resolve()}", flush=True)
    except (OSError, RuntimeError, KeyError, ValueError, subprocess.TimeoutExpired) as error:
        parser.exit(1, f"B2 interrumpido: {error}\n")


if __name__ == "__main__":
    main()
