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

Abre PowerShell en la raíz del repositorio con Docker Desktop en modo de contenedores Linux. Si acabas de clonar el repositorio, ejecuta `Copy-Item .env.example .env`, abre `.env` y cambia los valores de ejemplo. Usa claves distintas para el JWT del Gateway y el JWT interno.

Valida la configuración y levanta los servicios.

```powershell
docker compose config --quiet
docker compose up -d --build --wait --wait-timeout 240
docker compose ps
```

Con los puertos de ejemplo, comprueba el Gateway con `curl.exe -i http://127.0.0.1:8080/actuator/health`. La respuesta esperada es `HTTP 200` con `"status":"UP"`. Portainer se abre en `https://localhost:9443`.

En la prueba en Windows, el puerto `9443` no estaba disponible. El Gateway se publicó en `18080` y Portainer en `19443`. Para cambiar los puertos en otro equipo, ajusta `SGRA_GATEWAY_PORT` o `SGRA_PORTAINER_PORT` en `.env`, vuelve a ejecutar `docker compose up -d` y revisa la columna `PORTS` de `docker compose ps`.

La comprobación de PostgreSQL abre una conexión a `db_refuerzos` con el usuario de Refuerzos. Compose espera a que PostgreSQL y Académico estén saludables antes de iniciar Refuerzos. El Gateway espera a Refuerzos. Las redes de datos y mensajería son internas y los datos de PostgreSQL, RabbitMQ y Portainer quedan en volúmenes.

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