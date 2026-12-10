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

- Repositorio: https://github.com/Yukisan-uwo/PFC-SGRA
- Commit base: `7340cdd5ddfc9d43efe3e1d397d76b8ae26407d3`
- Contrato de referencia del PFC: https://github.com/Yukisan-uwo/PFC-SGRA/blob/7340cdd5ddfc9d43efe3e1d397d76b8ae26407d3/api/openapi.yaml 

## Levantar la infraestructura

Abrir PowerShell 7 en la raíz del repositorio con Docker Desktop en modo de contenedores Linux.

Si es la primera ejecución, crear el archivo de configuración:

```powershell
Copy-Item .env.example .env
```

Abrir `.env` y reemplazar los valores de ejemplo por contraseñas propias. Las variables `SGRA_JWT_SECRET` y `SGRA_INTERNO_JWT_SECRET` requieren claves distintas, codificadas en Base64 y de al menos 32 bytes.

Para generar cada clave, ejecutar en PowerShell:

```powershell
[Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
```

Ejecutar el comando dos veces y asignar cada resultado a su variable correspondiente. El archivo `.env` no debe subirse al repositorio.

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

- B1: efecto del multi-stage build.
- B2: recuperación ante fallos.
- B3: escalado horizontal.

## Estructura del repositorio

- `src/`: código de los microservicios.
- `gateway/`: API Gateway.
- `docker/`: configuración de infraestructura.
- `experimentos/`: scripts experimentales.
- `data/`: datos crudos de los experimentos.
- `analysis/`: procesamiento de resultados, tablas y gráficos.
- `docs/`: contrato de la práctica e informe LaTeX.
- `evidencias/`: capturas de ejecución.