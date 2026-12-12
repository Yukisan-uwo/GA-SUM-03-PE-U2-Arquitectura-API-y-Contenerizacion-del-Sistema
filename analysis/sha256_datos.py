"""Genera o comprueba data/SHA256SUMS con los hashes de los datos crudos.

El formato es el mismo de la herramienta sha256sum de Linux y Git Bash:
    <hash>  <ruta relativa a data/>

Uso, desde la raíz del repositorio:
    python analysis/sha256_datos.py generar     crea data/SHA256SUMS
    python analysis/sha256_datos.py comprobar   verifica que nada cambió

Se genera una sola vez, cuando todas las mediciones terminaron.
"""

from hashlib import sha256
from pathlib import Path
import sys

DATOS = Path(__file__).resolve().parents[1] / "data"
ARCHIVO = DATOS / "SHA256SUMS"


def hash_de(ruta):
    """Calcula el SHA-256 de un archivo leyéndolo por bloques."""
    calculo = sha256()
    with ruta.open("rb") as archivo:
        for bloque in iter(lambda: archivo.read(65536), b""):
            calculo.update(bloque)
    return calculo.hexdigest()


EXCLUIDOS = {"SHA256SUMS", ".gitkeep"}


def datos_crudos():
    """Todos los archivos de datos bajo data/, en orden estable."""
    return sorted(
        ruta for ruta in DATOS.rglob("*")
        if ruta.is_file() and ruta.name not in EXCLUIDOS
    )


def generar():
    rutas = datos_crudos()
    if not rutas:
        sys.exit("No hay archivos de datos en data/.")
    lineas = [f"{hash_de(r)}  {r.relative_to(DATOS).as_posix()}" for r in rutas]
    ARCHIVO.write_text("\n".join(lineas) + "\n", encoding="utf-8", newline="\n")
    print(f"SHA256SUMS generado con {len(lineas)} archivos:")
    print("\n".join(lineas))


def comprobar():
    if not ARCHIVO.exists():
        sys.exit("No existe data/SHA256SUMS. Ejecuta primero: generar")
    errores = 0
    registrados = set()
    for linea in ARCHIVO.read_text(encoding="utf-8").splitlines():
        esperado, relativo = linea.split(maxsplit=1)
        registrados.add(relativo)
        ruta = DATOS / relativo
        if not ruta.exists():
            print(f"FALTA       {relativo}")
            errores += 1
        elif hash_de(ruta) != esperado:
            print(f"MODIFICADO  {relativo}")
            errores += 1
        else:
            print(f"OK          {relativo}")
    for ruta in datos_crudos():
        if ruta.relative_to(DATOS).as_posix() not in registrados:
            print(f"SIN HASH    {ruta.relative_to(DATOS).as_posix()}")
            errores += 1
    if errores:
        sys.exit(f"{errores} problema(s) encontrados.")
    print("Todos los datos coinciden con SHA256SUMS.")


if __name__ == "__main__":
    acciones = {"generar": generar, "comprobar": comprobar}
    if len(sys.argv) != 2 or sys.argv[1] not in acciones:
        sys.exit("Uso: python analysis/sha256_datos.py generar|comprobar")
    acciones[sys.argv[1]]()
