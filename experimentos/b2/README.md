# B2. Recuperación ante fallos de Refuerzos

**Objetivo.** Observar qué devuelve el Gateway cuando se detiene PostgreSQL y medir el tiempo que tarda en recuperarse la consulta después de que termina el proceso Java de Refuerzos.

**Hipótesis previa a las mediciones.** Con PostgreSQL detenido, la consulta de una solicitud existente devolverá un error HTTP de servidor (5xx). Al terminar Java, la política `unless-stopped` reiniciará el contenedor y la consulta volverá a responder HTTP 200 dentro de 120 segundos. Se contrastarán ambas hipótesis con las cinco corridas.

## Preparación

1. Levanta la versión que el equipo va a entregar. Usa una sola réplica de Refuerzos y mantén la misma configuración para las cinco corridas.
2. Inicia sesión en Postman como `estudiante.demo` y crea una solicitud de refuerzo. Guarda su ID y úsalo con la misma cuenta. Con `--desde-compose`, el script toma la clave demo resuelta por Compose y obtiene el JWT para hacer `GET /api/v1/solicitudes/{id}`. También puedes ingresar la clave en el aviso oculto si ejecutas el script sin ese argumento.
3. Verifica la referencia desde la raíz del repositorio. Indica el puerto del Gateway que aparezca en `docker compose ps`.

```powershell
$idSolicitud = Read-Host 'ID de tu solicitud de prueba'
python .\experimentos\b2\medir_b2.py --solicitud-id $idSolicitud --puerto 18080 --desde-compose --solo-base
```

La referencia debe mostrar HTTP 200 con PostgreSQL y Refuerzos en `healthy`. Este paso permite revisar la cuenta y el ID antes de iniciar las fallas.

## Cinco corridas

```powershell
whoami
hostname
Get-Date
git log -1 --oneline
docker compose ps
python .\experimentos\b2\medir_b2.py --solicitud-id $idSolicitud --puerto 18080 --desde-compose
```

En cada corrida, el script detiene PostgreSQL y espera 60 segundos para dar tiempo a varias verificaciones de salud. Después registra el HTTP que recibió, el cuerpo del error si lo hubo y la última salud observada de Refuerzos. Si la conexión falla o agota su tiempo, deja vacío el código HTTP y escribe el error observado. Luego inicia PostgreSQL y espera a que la consulta vuelva a dar 200.

Con el sistema recuperado, envía `SIGTERM` a Java desde el contenedor. Mide desde el envío de la señal hasta la primera consulta que devuelve HTTP 200 después de que aumenta `RestartCount` y Refuerzos vuelve a `healthy`. El script intenta revisar el estado cada segundo, con un plazo de 120 segundos y un timeout HTTP de 5 segundos por petición. También muestra los eventos `die` y `start` de Docker para contrastar el reinicio. Si se agota el plazo, la corrida queda incompleta y el script conserva las filas que alcanzó a registrar.

Toma capturas de la referencia, de la caída y de la recuperación. Deja visible en una consola el usuario, el equipo y la fecha de la sesión. Conserva la salida real de las cinco corridas junto con las capturas.

## Archivos para el análisis

| Archivo | Columnas |
| --- | --- |
| `data/b2/b2_caida_bd.csv` | `fecha_hora`, `repeticion`, `endpoint`, `codigo_http`, `mensaje_error`, `estado_healthcheck` |
| `data/b2/b2_reinicio.csv` | `fecha_hora`, `repeticion`, `contenedor`, `tiempo_recuperacion_s` |

Los CSV se escriben en UTF-8, separados por coma, con punto decimal y fechas ISO 8601 con zona horaria. Una ejecución completa produce cinco filas por archivo. Para volver a medir y conservar los CSV anteriores, usa `--salida` con otra carpeta. Comparte los CSV originales con Mera para el `SHA256SUMS` del equipo.
