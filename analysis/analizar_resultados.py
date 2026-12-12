"""Procesa los CSV de los experimentos B1, B2 y B3 de la PE-U2.

Lee los datos crudos de data/, comprueba sus columnas, calcula las
estadísticas de cada experimento y genera las tablas LaTeX y los gráficos
que usa el informe. Ningún valor se escribe a mano: todo sale de los CSV.

Uso, desde la raíz del repositorio:
    python analysis/analizar_resultados.py

Salidas:
    analysis/tablas/*.tex      tablas para \\input en docs/main.tex
    analysis/figuras/*.pdf     gráficos vectoriales para el informe
    analysis/figuras/*.png     las mismas figuras para el README
    analysis/resumen.csv       valores clave para las conclusiones
"""

from pathlib import Path
from urllib.parse import urlparse
import sys

import matplotlib

matplotlib.use("Agg")  # genera archivos sin abrir ventanas
import matplotlib.pyplot as plt
from matplotlib.ticker import FuncFormatter
import pandas as pd

RAIZ = Path(__file__).resolve().parents[1]
DATOS = RAIZ / "data"
TABLAS = RAIZ / "analysis" / "tablas"
FIGURAS = RAIZ / "analysis" / "figuras"

# Columnas acordadas por el equipo para cada CSV.
COLUMNAS = {
    "b1/b1_imagenes.csv": [
        "fecha_hora", "variante", "repeticion", "build_sin_cache_s",
        "build_con_cache_s", "tamano_imagen_mb", "arranque_healthy_s",
    ],
    "b2/b2_caida_bd.csv": [
        "fecha_hora", "repeticion", "endpoint", "codigo_http",
        "mensaje_error", "estado_healthcheck",
    ],
    "b2/b2_reinicio.csv": [
        "fecha_hora", "repeticion", "contenedor", "tiempo_recuperacion_s",
    ],
    "b3/b3_carga.csv": [
        "fecha_hora", "replicas", "repeticion", "total_solicitudes",
        "concurrencia", "latencia_media_ms", "p95_ms", "solicitudes_por_s",
        "errores_pct",
    ],
}
MINIMO_REPETICIONES = {"b1": 3, "b2": 5, "b3": 3}

# Dos series por gráfico: azul y naranja, distinguibles con daltonismo.
# La segunda serie lleva además rayado para impresión en escala de grises.
COLOR_A, COLOR_B = "#257de0", "#f47230"
TINTA, TINTA_SUAVE, REJILLA = "#1f1f1f", "#5c5c5c", "#e3e3e3"

plt.rcParams.update({
    "font.family": "DejaVu Sans",
    "font.size": 9,
    "axes.edgecolor": TINTA_SUAVE,
    "axes.labelcolor": TINTA,
    "xtick.color": TINTA_SUAVE,
    "ytick.color": TINTA_SUAVE,
    "axes.spines.top": False,
    "axes.spines.right": False,
    "axes.grid": True,
    "axes.grid.axis": "y",
    "grid.color": REJILLA,
    "grid.linewidth": 0.8,
    "axes.axisbelow": True,
    "legend.frameon": False,
})

resumen = []  # filas (experimento, metrica, valor, unidad)


# ----------------------------------------------------------------------
# Utilidades
# ----------------------------------------------------------------------

def leer(relativo):
    """Lee un CSV y comprueba que tenga exactamente las columnas acordadas."""
    ruta = DATOS / relativo
    if not ruta.exists():
        print(f"[omitido] No existe {ruta.relative_to(RAIZ)}")
        return None
    tabla = pd.read_csv(ruta, encoding="utf-8-sig")
    faltan = set(COLUMNAS[relativo]) - set(tabla.columns)
    if faltan:
        sys.exit(f"[error] {relativo}: faltan columnas {sorted(faltan)}")
    print(f"[leído] {relativo}: {len(tabla)} filas")
    return tabla


def avisar_repeticiones(tabla, experimento, grupo=None):
    """Advierte si algún grupo tiene menos repeticiones que las exigidas."""
    minimo = MINIMO_REPETICIONES[experimento]
    conteo = tabla.groupby(grupo)["repeticion"].nunique() if grupo else \
        pd.Series({"todas": tabla["repeticion"].nunique()})
    for nombre, n in conteo.items():
        if n < minimo:
            print(f"[aviso] {experimento} ({nombre}): {n} repeticiones, "
                  f"se exigen al menos {minimo}")


def estadisticas(serie):
    """Media, desviación estándar, mínimo, máximo y n de una serie."""
    return {
        "media": serie.mean(), "de": serie.std(ddof=1),
        "min": serie.min(), "max": serie.max(), "n": serie.count(),
    }


def cambio_pct(antes, despues):
    """Variación porcentual de 'antes' a 'despues'."""
    return (despues - antes) / antes * 100


def num(valor, decimales=2):
    """Número con coma decimal y signo menos tipográfico para el informe."""
    if pd.isna(valor):
        return "--"
    texto = f"{valor:.{decimales}f}".replace(".", "{,}")
    return texto.replace("-", "$-$", 1) if texto.startswith("-") else texto


def escribir_tabla(nombre, titulo, etiqueta, columnas, filas, nota=None):
    """Escribe una tabla LaTeX con booktabs lista para \\input."""
    formato = "l" + "r" * (len(columnas) - 1)
    lineas = [
        "% Archivo generado por analysis/analizar_resultados.py. No editar.",
        "\\begin{table}[htbp]",
        "\\centering",
        "\\small",
        f"\\caption{{{titulo}}}",
        f"\\label{{{etiqueta}}}",
        f"\\begin{{tabular}}{{{formato}}}",
        "\\toprule",
        " & ".join(f"\\textbf{{{c}}}" for c in columnas) + " \\\\",
        "\\midrule",
    ]
    lineas += [" & ".join(str(c) for c in fila) + " \\\\" for fila in filas]
    lineas += ["\\bottomrule", "\\end{tabular}"]
    if nota:
        lineas += ["\\par\\smallskip", f"\\footnotesize {nota}"]
    lineas += ["\\end{table}", ""]
    TABLAS.mkdir(parents=True, exist_ok=True)
    (TABLAS / f"{nombre}.tex").write_text("\n".join(lineas), encoding="utf-8")
    print(f"[tabla]  analysis/tablas/{nombre}.tex")


def guardar_figura(figura, nombre):
    FIGURAS.mkdir(parents=True, exist_ok=True)
    figura.tight_layout()
    for extension in ("pdf", "png"):
        figura.savefig(FIGURAS / f"{nombre}.{extension}", dpi=200)
    plt.close(figura)
    print(f"[figura] analysis/figuras/{nombre}.pdf")


def barras_comparadas(ejes, etiquetas, medias, desviaciones, unidad, titulo):
    """Dos barras con su desviación estándar y el valor medio encima."""
    colores = [COLOR_A, COLOR_B]
    barras = ejes.bar(etiquetas, medias, yerr=desviaciones, width=0.55,
                      color=colores, edgecolor="white", linewidth=2,
                      capsize=4, error_kw={"ecolor": TINTA_SUAVE, "lw": 1})
    barras[1].set_hatch("///")
    for barra, media, de in zip(barras, medias, desviaciones):
        altura = media + (de if pd.notna(de) else 0)  # sobre la barra de error
        ejes.annotate(num(media).replace("{,}", ","),
                      (barra.get_x() + barra.get_width() / 2, altura),
                      xytext=(0, 4), textcoords="offset points",
                      ha="center", va="bottom", color=TINTA, fontsize=8)
    ejes.set_title(titulo, fontsize=9, color=TINTA, loc="left")
    ejes.set_ylabel(unidad)
    tope = max(m + (d if pd.notna(d) else 0)
               for m, d in zip(medias, desviaciones))
    ejes.set_ylim(0, tope * 1.3 if tope > 0 else 1)  # todo en cero: eje 0-1
    ejes.yaxis.set_major_formatter(
        FuncFormatter(lambda v, _: f"{v:g}".replace(".", ",")))


# ----------------------------------------------------------------------
# B1. Efecto del multi-stage build
# ----------------------------------------------------------------------

def analizar_b1():
    tabla = leer("b1/b1_imagenes.csv")
    if tabla is None:
        return
    avisar_repeticiones(tabla, "b1", "variante")

    metricas = [
        ("tamano_imagen_mb", "Tamaño de imagen", "MB"),
        ("build_sin_cache_s", "Construcción sin caché", "s"),
        ("build_con_cache_s", "Construcción con caché", "s"),
        ("arranque_healthy_s", "Arranque hasta healthy", "s"),
    ]
    variantes = [("una_etapa", "Una etapa"), ("multietapa", "Multietapa")]
    grupos = {v: tabla[tabla["variante"] == v] for v, _ in variantes}
    for v, _ in variantes:
        if grupos[v].empty:
            sys.exit(f"[error] B1: no hay filas con variante '{v}'")

    filas = []
    for columna, nombre, unidad in metricas:
        una = estadisticas(grupos["una_etapa"][columna])
        multi = estadisticas(grupos["multietapa"][columna])
        variacion = cambio_pct(una["media"], multi["media"])
        filas.append([
            f"{nombre} ({unidad})",
            f"{num(una['media'])} $\\pm$ {num(una['de'])}",
            f"{num(multi['media'])} $\\pm$ {num(multi['de'])}",
            f"{num(variacion)}\\,\\%",
        ])
        resumen.append(("B1", f"{columna}_una_etapa", una["media"], unidad))
        resumen.append(("B1", f"{columna}_multietapa", multi["media"], unidad))
        resumen.append(("B1", f"{columna}_variacion", variacion, "%"))

    n = f"{grupos['una_etapa']['repeticion'].nunique()} y " \
        f"{grupos['multietapa']['repeticion'].nunique()}"
    escribir_tabla(
        "b1_resumen",
        "Comparación entre la imagen de una etapa y la multietapa (media $\\pm$ desviación estándar).",
        "tab:b1",
        ["Métrica", "Una etapa", "Multietapa", "Variación"],
        filas,
        nota=f"Repeticiones por variante: {n}. La variación es "
             "(multietapa $-$ una etapa) / una etapa.",
    )

    figura, ejes = plt.subplots(2, 2, figsize=(7, 5))
    for eje, (columna, nombre, unidad) in zip(ejes.flat, metricas):
        medias = [grupos[v][columna].mean() for v, _ in variantes]
        desv = [grupos[v][columna].std(ddof=1) for v, _ in variantes]
        barras_comparadas(eje, [e for _, e in variantes], medias, desv,
                          unidad, nombre)
    guardar_figura(figura, "b1_comparacion")


# ----------------------------------------------------------------------
# B2. Recuperación ante fallos
# ----------------------------------------------------------------------

def analizar_b2():
    caida = leer("b2/b2_caida_bd.csv")
    if caida is not None:
        avisar_repeticiones(caida, "b2")
        caida["codigo_http"] = caida["codigo_http"].astype("Int64")
        codigos = caida["codigo_http"].map(
            lambda c: "sin respuesta" if pd.isna(c) else str(int(c)))
        conteo = (caida.assign(codigo=codigos,
                               estado_healthcheck=caida["estado_healthcheck"]
                               .fillna("sin dato"))
                  .groupby(["endpoint", "codigo", "estado_healthcheck"])
                  .size().reset_index(name="corridas"))
        filas = [[f"\\texttt{{{urlparse(f.endpoint).path or f.endpoint}}}", f.codigo, f.estado_healthcheck,
                  f.corridas] for f in conteo.itertuples()]
        escribir_tabla(
            "b2_caida_bd",
            "Respuesta del API y salud de Refuerzos con PostgreSQL detenido.",
            "tab:b2-caida",
            ["Endpoint", "Código HTTP", "Healthcheck", "Corridas"],
            filas,
            nota=f"Total de corridas: {caida['repeticion'].nunique()}.",
        )
        for codigo, cantidad in caida["codigo_http"].value_counts().items():
            resumen.append(("B2", f"caida_bd_http_{codigo}", cantidad, "corridas"))

    reinicio = leer("b2/b2_reinicio.csv")
    if reinicio is None:
        return
    incompletas = reinicio["tiempo_recuperacion_s"].isna().sum()
    if incompletas:
        print(f"[aviso] B2: {incompletas} corrida(s) sin tiempo de recuperación; "
              "se excluyen del cálculo")
    reinicio = reinicio.dropna(subset=["repeticion", "tiempo_recuperacion_s"])
    avisar_repeticiones(reinicio, "b2")
    datos = estadisticas(reinicio["tiempo_recuperacion_s"])
    escribir_tabla(
        "b2_reinicio",
        "Tiempo de recuperación de Refuerzos con la política de reinicio.",
        "tab:b2-reinicio",
        ["Contenedor", "Media (s)", "DE (s)", "Mín. (s)", "Máx. (s)", "n"],
        [[reinicio["contenedor"].iloc[0], num(datos["media"]),
          num(datos["de"]), num(datos["min"]), num(datos["max"]),
          datos["n"]]],
    )
    for clave in ("media", "de", "min", "max"):
        resumen.append(("B2", f"recuperacion_{clave}", datos[clave], "s"))

    figura, eje = plt.subplots(figsize=(6, 3))
    orden = reinicio.sort_values("repeticion")
    eje.bar(orden["repeticion"].astype(int).astype(str),
            orden["tiempo_recuperacion_s"], width=0.55, color=COLOR_A,
            edgecolor="white", linewidth=2)
    eje.axhline(datos["media"], color=TINTA_SUAVE, linestyle="--", linewidth=1)
    media_txt = num(datos["media"]).replace("{,}", ",")
    eje.set_title(f"Recuperación tras detener Refuerzos "
                  f"(línea discontinua: media {media_txt} s)",
                  fontsize=9, color=TINTA, loc="left")
    eje.set_ylim(0, orden["tiempo_recuperacion_s"].max() * 1.15)
    eje.yaxis.set_major_formatter(
        FuncFormatter(lambda v, _: f"{v:g}".replace(".", ",")))
    eje.set_xlabel("Repetición")
    eje.set_ylabel("Tiempo de recuperación (s)")
    guardar_figura(figura, "b2_recuperacion")


# ----------------------------------------------------------------------
# B3. Escalado horizontal
# ----------------------------------------------------------------------

def analizar_b3():
    tabla = leer("b3/b3_carga.csv")
    if tabla is None:
        return
    avisar_repeticiones(tabla, "b3", "replicas")
    replicas = sorted(tabla["replicas"].unique())
    if len(replicas) != 2:
        sys.exit(f"[error] B3: se esperaban 2 configuraciones, hay {replicas}")
    menor, mayor = replicas

    metricas = [
        ("latencia_media_ms", "Latencia media", "ms"),
        ("p95_ms", "Percentil 95", "ms"),
        ("solicitudes_por_s", "Rendimiento", "solicitudes/s"),
        ("errores_pct", "Errores", "%"),
    ]
    grupos = {r: tabla[tabla["replicas"] == r] for r in replicas}

    filas = []
    for columna, nombre, unidad in metricas:
        a = estadisticas(grupos[menor][columna])
        b = estadisticas(grupos[mayor][columna])
        variacion = cambio_pct(a["media"], b["media"]) if a["media"] else float("nan")
        filas.append([
            f"{nombre} ({unidad.replace('%', chr(92) + '%')})",
            f"{num(a['media'])} $\\pm$ {num(a['de'])}",
            f"{num(b['media'])} $\\pm$ {num(b['de'])}",
            f"{num(variacion)}\\,\\%" if pd.notna(variacion) else "--",
        ])
        resumen.append(("B3", f"{columna}_{menor}_replica", a["media"], unidad))
        resumen.append(("B3", f"{columna}_{mayor}_replicas", b["media"], unidad))
        resumen.append(("B3", f"{columna}_variacion", variacion, "%"))

    carga = tabla[["total_solicitudes", "concurrencia"]].drop_duplicates()
    nota = "Carga aplicada: " + "; ".join(
        f"{f.total_solicitudes} solicitudes con {f.concurrencia} clientes"
        for f in carga.itertuples()) + "."
    escribir_tabla(
        "b3_resumen",
        f"Rendimiento con {menor} y {mayor} réplicas de Refuerzos (media $\\pm$ desviación estándar).",
        "tab:b3",
        ["Métrica", f"{menor} réplica", f"{mayor} réplicas", "Variación"],
        filas,
        nota=nota,
    )

    figura, ejes = plt.subplots(2, 2, figsize=(7, 5))
    etiquetas = [f"{menor} réplica", f"{mayor} réplicas"]
    for eje, (columna, nombre, unidad) in zip(ejes.flat, metricas):
        medias = [grupos[r][columna].mean() for r in replicas]
        desv = [grupos[r][columna].std(ddof=1) for r in replicas]
        barras_comparadas(eje, etiquetas, medias, desv, unidad, nombre)
    guardar_figura(figura, "b3_comparacion")


# ----------------------------------------------------------------------

def main():
    analizar_b1()
    analizar_b2()
    analizar_b3()
    if resumen:
        pd.DataFrame(resumen, columns=["experimento", "metrica", "valor",
                                       "unidad"]) \
            .round(3).to_csv(RAIZ / "analysis" / "resumen.csv", index=False)
        print("[resumen] analysis/resumen.csv")


if __name__ == "__main__":
    main()
