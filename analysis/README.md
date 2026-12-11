# Análisis de resultados

Scripts que procesan los datos crudos de `data/` y generan las tablas y los gráficos del informe. Ninguna tabla ni gráfico se edita a mano.

## Requisitos

Python 3.11 o superior.

```cmd
pip install -r analysis/requirements.txt
```

## Generar tablas y gráficos

Desde la raíz del repositorio:

```cmd
python analysis/analizar_resultados.py
```

| Entrada | Salida |
| --- | --- |
| `data/b1/b1_imagenes.csv` | `tablas/b1_resumen.tex`, `figuras/b1_comparacion.pdf` |
| `data/b2/b2_caida_bd.csv` | `tablas/b2_caida_bd.tex` |
| `data/b2/b2_reinicio.csv` | `tablas/b2_reinicio.tex`, `figuras/b2_recuperacion.pdf` |
| `data/b3/b3_carga.csv` | `tablas/b3_resumen.tex`, `figuras/b3_comparacion.pdf` |

También genera `resumen.csv` con los valores medios y las variaciones porcentuales que se citan en las conclusiones. Cada figura se guarda en PDF para el informe y en PNG para consulta.

El script comprueba que cada CSV tenga las columnas acordadas y avisa si un experimento tiene menos repeticiones de las exigidas: 3 en B1 y B3, y 5 en B2. Si falta un CSV, omite ese experimento y continúa con los demás.

## Integridad de los datos crudos

Cuando terminan todas las mediciones se genera `data/SHA256SUMS` una sola vez:

```cmd
python analysis/sha256_datos.py generar
```

Para comprobar que los datos no cambiaron:

```cmd
python analysis/sha256_datos.py comprobar
```

El archivo usa el formato de `sha256sum`, así que en Git Bash también se puede comprobar con `cd data && sha256sum -c SHA256SUMS`.
