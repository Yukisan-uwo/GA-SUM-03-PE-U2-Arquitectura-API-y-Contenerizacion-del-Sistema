# GA-SUM-03 — PE-U2: Arquitectura, API y Contenerización del Sistema

## Datos generales

- **Asignatura:** Aplicaciones Distribuidas.
- **Equipo:** CGMZ.
- **Sistema:** Sistema de Gestión de Refuerzos Académicos (SGRA).
- **Semana:** 7.

## Integrantes

| Integrante | Responsabilidad |
|---|---|
| Zambrano Párraga Luis Mario | Implementación del microservicio y experimento B1 |
| Calderón Saltos Joseph Alexander | Infraestructura y experimento B2 |
| García Sangoquiza Roger Steven | Escalabilidad y experimento B3 |
| Mera Jumbo Allison Michelle | Validación del API y procesamiento de resultados |

## Código base

Se utiliza como punto de partida la implementación correspondiente a la entrega 2 del PFC-SGRA.

- Repositorio de origen: https://github.com/Yukisan-uwo/PFC-SGRA
- Commit base: `7340cdd5ddfc9d43efe3e1d397d76b8ae26407d3`
- Contrato de referencia: [OpenAPI del PFC](https://github.com/Yukisan-uwo/PFC-SGRA/blob/7340cdd5ddfc9d43efe3e1d397d76b8ae26407d3/api/openapi.yaml)

### Incorporación del código existente

El commit [`8eb42e8`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/8eb42e8), realizado el 8 de diciembre de 2026, corresponde a la incorporación del código existente de la entrega 2 del PFC.

Este commit registra 18.025 líneas añadidas debido a la importación de los microservicios Refuerzos y Académico, el API Gateway, el contrato OpenAPI y los archivos de configuración del despliegue.

De los archivos añadidos, 71 coinciden íntegramente con los del commit de origen y representan 17.959 líneas.

Las adaptaciones realizadas específicamente para esta práctica se encuentran registradas en los commits posteriores y en la bitácora del equipo.

## Levantar la infraestructura

Abrir Windows PowerShell 5.1 o PowerShell 7 en la raíz del repositorio con Docker Desktop en modo de contenedores Linux.

### Preparación del entorno

Si es la primera ejecución, generar el archivo de configuración.

Con Windows PowerShell 5.1:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File preparar-entorno.ps1
```

Con PowerShell 7:

```powershell
pwsh -NoProfile -File preparar-entorno.ps1
```

El script genera contraseñas aleatorias para PostgreSQL, RabbitMQ y las tres cuentas de demostración, además de dos claves JWT independientes de 32 bytes codificadas en Base64.

**Importante:** no copiar directamente `.env.example` sin reemplazar sus valores. Las contraseñas que comienzan por `CAMBIAR_` no habilitan las cuentas de demostración y las claves JWT provisionales no permiten iniciar los servicios.

El archivo `.env` es local, no debe subirse al repositorio y no se sobrescribe si ya existe. Las contraseñas generadas pueden consultarse localmente para configurar Postman.

### Cuentas de demostración

| Usuario | Rol | Variable de contraseña |
|---|---|---|
| `estudiante.demo` | ESTUDIANTE | `SGRA_DEMO_PASSWORD` |
| `estudiante.aislamiento.demo` | ESTUDIANTE | `SGRA_AISLAMIENTO_PASSWORD` |
| `docente.demo` | DOCENTE | `SGRA_DOCENTE_PASSWORD` |

Las dos cuentas adicionales se habilitan al configurar sus respectivas contraseñas en `.env`. Permiten comprobar el aislamiento entre estudiantes y la autorización para modificar el estado de las solicitudes.

### Despliegue de los contenedores

Validar la configuración y levantar los servicios:

```powershell
docker compose config --quiet
docker compose up -d --build --wait --wait-timeout 240
docker compose ps
```

Con los puertos de ejemplo, comprobar el estado del API Gateway:

```powershell
curl.exe -i http://127.0.0.1:8080/actuator/health
```

La respuesta esperada es HTTP 200 con `"status":"UP"`.

Portainer se encuentra disponible en:

https://localhost:9443

Si los puertos están ocupados, modificar `SGRA_GATEWAY_PORT` o `SGRA_PORTAINER_PORT` en `.env`. Durante una prueba en Windows se utilizaron los puertos 18080 para el Gateway y 19443 para Portainer debido a conflictos con los puertos predeterminados.

Después de modificar los puertos, ejecutar:

```powershell
docker compose up -d
docker compose ps
```

La columna `PORTS` muestra los puertos publicados.

La comprobación de salud de PostgreSQL establece una conexión con `db_refuerzos` utilizando el usuario de Refuerzos. Docker Compose espera a que PostgreSQL y Académico estén saludables antes de iniciar Refuerzos, mientras que el API Gateway espera a Refuerzos.

Las redes de datos y mensajería son internas. PostgreSQL, RabbitMQ y Portainer utilizan volúmenes para conservar sus datos.

### Primer acceso a Portainer

Abre Portainer y consulta el token de configuración en los logs del contenedor.

```powershell
docker compose logs --no-color --tail 80 portainer 2>&1 | Select-String 'setup_token=' | Select-Object -Last 1
```

Copia el valor de `setup_token` al formulario, crea el usuario administrador con una contraseña de al menos 12 caracteres y entra a **Get Started → local → Containers**. Busca `sgra-pe-u2` para ver los contenedores de la práctica. Si el formulario indica que se agotó el tiempo de configuración, ejecuta `docker compose restart portainer` y consulta el token nuevo con el mismo comando.

## Experimentos

Los procedimientos, requisitos y comandos necesarios para reproducir cada experimento se encuentran en los siguientes documentos:

| Experimento | Protocolo | Datos originales |
|---|---|---|
| B1. Efecto del multi-stage build | [Instrucciones](experimentos/b1/README.md) | [Datos B1](data/b1/) |
| B2. Recuperación ante fallos | [Instrucciones](experimentos/b2/README.md) | [Datos B2](data/b2/) |
| B3. Escalado horizontal | [Instrucciones](experimentos/b3/README.md) y [protocolo](experimentos/b3/protocolo.md) | [Datos B3](data/b3/) |

Las nuevas ejecuciones deben realizarse en una copia de trabajo independiente, conservando los datos originales de la práctica.

La integridad de los 53 archivos de datos experimentales se comprueba mediante:

```cmd
python analysis/sha256_datos.py comprobar
```

## Pruebas de la API con Postman

1. Levanta el sistema con `docker compose up -d --build --wait`.
2. En Postman, importa `docs/api/SGRA-PE-U2.postman_collection.json` y `docs/api/SGRA-PE-U2-Docker.postman_environment.json`.
3. Selecciona el entorno **SGRA PE-U2 Docker local** y escribe en `contrasena`, `contrasenaAislamiento` y `contrasenaDocente` los valores de `SGRA_DEMO_PASSWORD`, `SGRA_AISLAMIENTO_PASSWORD` y `SGRA_DOCENTE_PASSWORD` de tu `.env`.
4. Ejecuta la colección completa con **Run collection**. Debe aprobar las 35 pruebas.

El Gateway admite cinco inicios de sesión por minuto y cada ejecución hace tres, así que entre dos ejecuciones completas hay que esperar un minuto.

## Análisis de resultados

Requiere Python 3.11 o superior. Desde la raíz del repositorio:

```cmd
pip install -r analysis/requirements.txt
python analysis/analizar_resultados.py
python analysis/sha256_datos.py comprobar
```

El primer comando genera las tablas en `analysis/tablas/` y los gráficos en `analysis/figuras/` a partir de los CSV de `data/`. El segundo comprueba que los datos crudos coincidan con `data/SHA256SUMS`.

## Compilación del informe

- **Compilador:** pdfLaTeX con biber, con TeX Live 2023 o posterior, o con MiKTeX.
- **Archivo principal:** `docs/main.tex`.
- **Paquetes:** `babel` (español), `biblatex` con estilo `ieee` (paquete `biblatex-ieee`), `csquotes`, `booktabs`, `tabularx`, `longtable`, `float`, `listings`, `xcolor`, `graphicx`, `hyperref`, `url`, `lmodern` y `microtype`. MiKTeX los instala automáticamente la primera vez que se compila.

Desde la carpeta `docs/`, en este orden:

```cmd
cd docs
pdflatex main
biber main
pdflatex main
pdflatex main
```

El informe incluye las tablas y figuras de `analysis/`, por lo que el script de análisis debe ejecutarse antes de compilar si los datos cambiaron. El resultado es `docs/main.pdf`.

## Video de demostración

Video grupal de la implementación, despliegue, pruebas funcionales y experimentación del SGRA: https://youtu.be/_Aa157QHHtw

## Informe final

- [Informe de la práctica experimental (PDF)](docs/main.pdf)
- [Resultados consolidados](analysis/resumen.csv)
- [Bitácora del equipo](BITACORA.md)
- [Evidencias de ejecución](evidencias/)
