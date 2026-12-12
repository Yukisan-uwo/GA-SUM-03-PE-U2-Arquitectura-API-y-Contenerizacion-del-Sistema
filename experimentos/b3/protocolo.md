# Protocolo B3: escalado horizontal

## Objetivo e hipótesis previos

Comparar `GET /api/v1/solicitudes` con JWT válido, detrás del mismo Gateway y
Nginx, con una y tres réplicas de Refuerzos.

Se espera que tres réplicas aumenten el rendimiento y reduzcan el P95 respecto
de una réplica sin incrementar el porcentaje de errores. No se presupone una
mejora proporcional: Gateway, PostgreSQL y el generador comparten equipo.

## Condiciones

- hey **v0.1.5**, 500 solicitudes por corrida, 20 clientes concurrentes.
- Tres repeticiones por configuración: 3000 solicitudes medidas en total.
- Orden: 1 réplica/repetición 1; 3/r1; 3/r2; 1/r2; 1/r3; 3/r3.
- Mismo endpoint, cuenta `estudiante.demo`, datos, imágenes, equipo y versiones.
- Cada corrida realiza 30 consultas de calentamiento, excluidas de las métricas.
- No vaciar ni cambiar la base de datos entre corridas. El endpoint es de lectura.
- Esperar todos los servicios saludables; tras escalar, esperar al menos
  10 segundos adicionales para estabilizar DNS antes de iniciar una corrida.
- Mantener una pausa de al menos 60 segundos entre corridas. No ejecutar otros
  experimentos ni compilaciones durante la carga.
- Configurar `SGRA_RATE_LIMIT_USUARIO=10000` tanto con una como con tres réplicas.
- Obtener un token por corrida. El login queda fuera del intervalo medido.
  La pausa evita interferir con los cinco intentos de login por minuto.
- Conservar todas las corridas, incluso si hay errores. No sustituir
  silenciosamente una corrida desfavorable.

## Preparación

Usar Python 3.11 o superior, Docker Compose y el bloque de balanceo corregido.
Se puede compilar hey sin instalar Go en el sistema, desde fish en la raíz:

```fish
mkdir -p /tmp/opencode/b3-herramientas
docker run --rm --user (id -u):(id -g) -e CGO_ENABLED=0 -e GOCACHE=/tmp/go-cache -e GOPATH=/tmp/go -e GOBIN=/salida --mount type=bind,src=/tmp/opencode/b3-herramientas,dst=/salida golang:1.25.5-alpine go install github.com/rakyll/hey@v0.1.5
```

El binario es auxiliar, no se sube al repositorio. Se registra su SHA-256 en cada
corrida. La descarga y compilación requieren red y deben terminar antes de medir.

Probar el parser con datos sintéticos:

```fish
python -B -m unittest discover -s experimentos/b3 -p 'test_*.py' -v
```

## Ejecución

Preparar una réplica (usar el mismo prefijo para tres réplicas):

```fish
env SGRA_RATE_LIMIT_USUARIO=10000 docker compose -f docker-compose.yml -f compose.escalado.yml up -d --wait --wait-timeout 300 --scale servicio-refuerzos=1 api-gateway
```

Tras esperar la estabilización, ejecutar desde la raíz:

```fish
python -B experimentos/b3/medir_b3.py --hey /tmp/opencode/b3-herramientas/hey --replicas 1 --repeticion 1
```

La contraseña local de `estudiante.demo` se solicita sin mostrarla. No incluirla
como argumento. Si se utiliza un proyecto o puerto diferente:

```fish
python -B experimentos/b3/medir_b3.py --hey /tmp/opencode/b3-herramientas/hey --proyecto roger-b3-validacion --base-url http://127.0.0.1:28080 --replicas 1 --repeticion 1
```

Repetir según el orden establecido, cambiando `--replicas` y `--repeticion`.
Antes de cada cambio de configuración, utilizar Compose para escalar. El script
no escala: rechaza un número de réplicas distinto del solicitado, servicios sin
salud o un límite experimental diferente de 10000.

El proyecto y puerto predeterminados son `sgra-pe-u2` y 8080. Deben corresponder
al mismo despliegue; no apuntar a otro Gateway. La comprobación de distribución
por IP se realiza conforme al `README.md` de esta carpeta.

## Salidas y métricas

- `data/b3/b3_carga.csv`: una fila por corrida y las nueve columnas acordadas.
- `data/b3/crudos/rN-repM-hey.txt`: salida original completa de hey.
- `data/b3/crudos/rN-repM-stderr.txt`: salida de error original, incluso vacía.
- `data/b3/crudos/rN-repM-entorno.json`: fecha/hora con zona, equipo,
  configuración, imágenes, redes, versiones, revisión y hashes del script/hey.
- `data/b3/crudos/rN-repM-nginx.txt`: destinos y estados observados desde
  el inicio de la carga para contrastar distribución con las IP registradas.

Se registra la media y el P95 de hey en milisegundos. hey muestra segundos con
cuatro decimales, por lo que la resolución del resumen es 0,1 ms. Las latencias
incluyen respuestas HTTP erróneas, pero hey excluye los fallos de transporte
de sus estadísticas de latencia. El rendimiento contabiliza solicitudes
completadas, incluidas las fallidas, por segundo de ejecución.

El porcentaje de errores es `100 × (500 − respuestas HTTP 200) / 500`, incluyendo
errores de transporte y estados inesperados. El parser exige que el total
de respuestas y errores contabilizados coincida con 500. Si no hay métricas
interpretables, conserva los crudos y no inventa una fila.

No ejecutar dos instancias del script simultáneamente. No repetir identificadores
de corrida ni editar los CSV después de medir. Si una corrida queda incompleta,
conservar sus archivos y coordinar un identificador de sesión adicional antes
de repetir. Allisson genera `SHA256SUMS` cuando estén todos los datos definitivos.

## Entorno y evidencias

Registrar adicionalmente CPU, RAM, espacio, distribución, Docker/Compose y
programas concurrentes. La presencia de contenedores ajenos debe documentarse;
no detenerlos sin autorización. Docker Engine en Linux es distinto del entorno
Docker Desktop indicado en el enunciado y debe declararse en el informe.

Guardar capturas personales de una y tres réplicas, distribución por IP,
ejecución de carga y resultados, mostrando usuario, máquina, fecha y hora.
Las pruebas sintéticas no se guardan en `data/` ni se presentan como resultados.

El JWT no se guarda en los archivos, pero hey lo recibe como argumento y puede
ser visible a procesos locales autorizados. No capturar listas de argumentos
durante la carga ni ejecutar sobre un equipo compartido no confiable.

Tras medir, restablecer el límite a 60 y una réplica:

```fish
env SGRA_RATE_LIMIT_USUARIO=60 docker compose -f docker-compose.yml -f compose.escalado.yml up -d --wait --wait-timeout 300 --scale servicio-refuerzos=1 api-gateway
```

Si se usó `-p`, conservar ese nombre en todos los comandos Compose.
Este protocolo y el script no acreditan por sí mismos mediciones realizadas.
