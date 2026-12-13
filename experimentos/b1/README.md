# B1. Efecto de la construcción multi-stage

## Objetivo

Evaluar el efecto de la construcción multi-stage sobre el tamaño de la imagen Docker, el tiempo de construcción con y sin caché y el tiempo de arranque del microservicio Refuerzos.

## Hipótesis

La imagen construida mediante multi-stage reducirá al menos un 50 % su tamaño respecto a la imagen construida en una sola etapa.

También se espera que la construcción con caché reduzca el tiempo de compilación después de modificar una línea del código fuente. El tiempo de arranque se analizará a partir de los resultados obtenidos.

## Diseño experimental

Se comparan dos variantes del mismo microservicio:

- Una etapa: conserva el JDK, Maven, las dependencias y el código fuente en la imagen final.
- Multietapa: utiliza un JDK para compilar y una imagen JRE para ejecutar el archivo JAR.

Ambas variantes utilizan Java 21, imágenes base fijadas mediante digest, el mismo código fuente, las mismas pruebas y las mismas condiciones de ejecución.

Se realizan tres repeticiones por variante, alternando el orden de ejecución para reducir el efecto del orden de las mediciones.

En cada repetición se registra:

1. Tiempo de construcción sin caché mediante `docker build --no-cache`.
2. Tiempo de construcción con caché después de modificar una línea del código fuente.
3. Tamaño de la imagen mediante `docker image inspect`.
4. Tiempo transcurrido desde el inicio del contenedor hasta la primera comprobación de salud exitosa.

Las imágenes base se descargan antes de medir. No se incluyen sus tiempos de descarga en el experimento.

La modificación del código se realiza sobre una copia temporal y consiste en agregar un comentario Java que no altera el comportamiento de la aplicación.

## Preparación

Ejecutar desde PowerShell 7 en la raíz del repositorio, con Docker Desktop iniciado:

```powershell
docker compose up -d --wait postgres servicio-academico
docker compose stop api-gateway servicio-refuerzos
```

Mantener PostgreSQL y Académico saludables durante todas las mediciones. Evitar otras construcciones, pruebas de carga o actividades que puedan alterar los resultados.

## Ejecución

```powershell
whoami
hostname
Get-Date
git log -1 --oneline
docker compose ps

pwsh -NoProfile -File experimentos/b1/medir-b1.ps1
```

El script crea un contenedor temporal por variante y lo elimina después de comprobar su estado de salud. Los volúmenes y los servicios originales no se eliminan.

Al finalizar, restaurar el despliegue normal:

```powershell
docker compose up -d --build --wait --wait-timeout 240
```

## Datos experimentales

Los resultados se almacenan en `data/b1/b1_imagenes.csv`.

| Columna | Descripción |
|---|---|
| fecha_hora | Fecha y hora ISO 8601 con zona horaria |
| variante | una_etapa o multietapa |
| repeticion | Número de repetición |
| build_sin_cache_s | Tiempo de construcción sin caché en segundos |
| build_con_cache_s | Tiempo de construcción con caché en segundos |
| tamano_imagen_mb | Tamaño de la imagen final en MB |
| arranque_healthy_s | Tiempo hasta la primera comprobación saludable en segundos |

Se utiliza UTF-8, separador de coma y punto decimal. El tamaño se convierte mediante 1 MB = 1 000 000 bytes.

Una ejecución completa genera seis registros y conserva las salidas originales de Docker en `data/b1/crudos/`.

Los archivos CSV no se modifican manualmente después de la medición.

## Criterio de evaluación

La hipótesis principal se contrasta mediante:

Reducción (%) = (1 - tamaño medio multietapa / tamaño medio una etapa) × 100

Se comparan también los tiempos medios de construcción y arranque de ambas variantes.

Los resultados preliminares utilizados para verificar el funcionamiento de los Dockerfiles no forman parte de las mediciones definitivas.

## Aclaración de evidencias

La captura `03-tamano-exacto-imagenes.png` corresponde a una prueba preliminar realizada antes de las mediciones definitivas.

Los resultados utilizados para el análisis experimental son los registrados en `data/b1/b1_imagenes.csv` y respaldados por la captura `05-resultados-experimentales-b1.png`.