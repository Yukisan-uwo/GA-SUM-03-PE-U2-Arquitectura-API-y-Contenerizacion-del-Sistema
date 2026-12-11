# Bitácora del equipo CGMZ

## 08/12/2026 — Preparación inicial del repositorio

**Participante:** Zambrano Párraga Luis Mario.

**Actividades realizadas:**

- Revisión de las instrucciones y criterios de evaluación de GA-SUM-03.
- Distribución de responsabilidades entre los integrantes.
- Incorporación del código base de la entrega 2 del PFC-SGRA.
- Creación de la estructura de carpetas para los experimentos, datos, documentación y evidencias.

**Problemas resueltos:**

- Corrección de la ruta de generación del archivo ZIP en PowerShell para importar el código base.

**Resultado:** estructura inicial preparada para el trabajo de los integrantes.

## 09/12/2026 — Adaptación del microservicio Refuerzos

**Participante:** Zambrano Párraga Luis Mario.

**Actividades realizadas:**

- Comparación del contrato OpenAPI de TL-03 con la implementación de E2.
- Creación de la migración V2 para incorporar el tema, comentario y participantes de las solicitudes.
- Adaptación de los métodos de creación y consulta al formato JSON del contrato.
- Incorporación de validaciones de matrícula, período académico y participantes.
- Actualización y ejecución de las pruebas unitarias.
- Construcción y despliegue del sistema mediante Docker Compose.
- Verificación de las migraciones V1 y V2 en PostgreSQL.
- Creación de una solicitud grupal mediante HTTP POST, obteniendo el código 201.
- Consulta de la solicitud registrada mediante HTTP GET, obteniendo el código 200.

**Problemas resueltos:**

- Diferencias entre los campos del contrato y el modelo de persistencia original.
- Integración de los cambios locales con los avances de infraestructura del equipo mediante Git rebase.

**Resultado:** 10 pruebas aprobadas sin fallos ni errores, seis contenedores en ejecución y migraciones V1 y V2 aplicadas correctamente. Se comprobó la creación y consulta de una solicitud grupal mediante peticiones HTTP autenticadas.

**Commit:** [aa28ac4](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/aa28ac45724d1f723e3a9ac941c06354e57ebf2e)

## 08/12/2026 — Estructura del repositorio y contrato base

**Participante:** Mera Jumbo Allison Michelle.

**Commits:** `af1f18e` — Crea estructura del repositorio e incorpora el contrato OpenAPI base del FORM-TL-03.

**Actividades realizadas:**

- Revisión del contrato OpenAPI de FORM-TL-03 y de las rutas del API Gateway definidas en la entrega 2.
- Identificación de diferencias entre ambos: rutas de sesiones, ausencia de endpoint de autenticación y dependencias con los servicios Académico y Espacios.
- Propuesta de los tres endpoints de la práctica: POST, GET por id y PATCH de solicitudes.
- Creación de las carpetas `experimentos`, `data`, `analysis` y `docs/api`, e incorporación del contrato base.

**Resultado:** contrato base incorporado y endpoints acordados con el responsable del microservicio.

## 09/12/2026 — Adaptación del contrato y pruebas automatizadas en Postman

**Participante:** Mera Jumbo Allison Michelle.

**Commits:**

- `9867dd3` — Adapta el contrato OpenAPI al alcance de la PE-U2 e incorpora autenticación y respuestas 403, 415 y 503.
- `73f65e9` — Agrega colección y entorno de Postman con login JWT, pruebas de solicitudes y rechazo sin token.

**Actividades realizadas:**

- Adaptación del contrato al alcance de la práctica: eliminación de las rutas de sesiones de refuerzo y asistencia, incorporación del login del Gateway y de las respuestas 403, 415 y 503.
- Validación del contrato en Swagger Editor sin errores.
- Creación de la colección de Postman con obtención automática del token, pruebas de creación, consulta, cancelación, consulta inexistente y rechazo sin token o con token inválido.
- Despliegue del sistema con Docker Compose y primera ejecución de la colección: 14 de 20 pruebas aprobadas.

**Problemas resueltos:**

- Docker Desktop no iniciaba porque la Plataforma de máquina virtual estaba desactivada. Se activaron VirtualMachinePlatform y WSL desde PowerShell como administrador y se reinició Windows.
- El servicio Académico quedaba `unhealthy` porque las claves JWT del `.env` no estaban en Base64. Se generaron claves de 32 bytes en Base64 con PowerShell.

**Resultado:** Contrato validado y colección funcionando contra el sistema contenerizado. Las 6 pruebas pendientes dependen de la operación PATCH y de la unificación del formato de errores.

## 10/12/2026 — Implementación de PATCH y seguridad del API

**Participante:** Zambrano Párraga Luis Mario.

**Actividades realizadas:**

- Implementación del endpoint PATCH para modificar el estado de las solicitudes.
- Incorporación de un bloqueo de registros mediante FOR UPDATE para controlar modificaciones concurrentes.
- Configuración de permisos y rutas en el API Gateway y Refuerzos.
- Incorporación de cuentas de demostración para estudiantes y docentes.
- Adaptación del formato de errores al contrato OpenAPI.
- Ejecución de 18 pruebas unitarias y de contexto.
- Verificación de la cancelación y aprobación de solicitudes mediante HTTP.
- Comprobación del rechazo de peticiones sin token y del acceso a solicitudes ajenas.
- Verificación de los cambios de estado y comentarios en PostgreSQL.

**Problemas resueltos:**

- Falta de enrutamiento y autorización para peticiones PATCH.
- Diferencias entre el formato de errores del Gateway y el contrato TL-03.
- Limitación de la autenticación a una única cuenta de demostración.

**Resultado:** 18 pruebas aprobadas sin fallos ni errores. Se comprobó la cancelación y aprobación de solicitudes con HTTP 200, el rechazo sin token con HTTP 401 y la denegación del acceso a solicitudes ajenas con HTTP 403.

## 09/12/2026 — Despliegue local de SGRA

**Participante:** Calderón Saltos Joseph Alexander.

**Commits:**

- [`5d4a810`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/5d4a81018ed106a9dee02c183bfbf49da708772e) — Configuración de infraestructura.
- [`67bd287`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/67bd287b31ddcd605646dc6a83855beb8daa73b4) — Pasos de despliegue y acceso a Portainer.

**Actividades realizadas:**

- Se levantó el proyecto `sgra-pe-u2` en Docker Desktop y se revisaron sus seis contenedores con `docker compose ps`.
- Se comprobó `GET /actuator/health` del Gateway en el puerto `18080`.
- Se configuró el acceso inicial a Portainer y se abrió la lista de contenedores en el entorno local.

**Problemas resueltos:**

- El puerto `9443` no estaba disponible y se usó `19443`.
- Al vencer el plazo de configuración inicial, se reinició Portainer y se obtuvo un token nuevo desde sus logs.

**Resultado:** Gateway respondió HTTP 200 con `status: UP`. Portainer mostró cinco contenedores en `healthy` y su propio contenedor en `running`.

**Evidencias:** [Compose](evidencias/despliegue/01-compose-ps.png), [estado del Gateway](evidencias/despliegue/02-gateway-health.png) y [contenedores en Portainer](evidencias/despliegue/03-portainer-contenedores.png).

## 10/12/2026 — Preparación del experimento B1

**Participante:** Zambrano Párraga Luis Mario.

**Actividades realizadas:**

- Optimización del Dockerfile multietapa mediante la separación de dependencias y código fuente.
- Creación del Dockerfile de una sola etapa para la comparación experimental.
- Incorporación de HEALTHCHECK en ambas variantes.
- Construcción preliminar de las dos imágenes Docker.
- Verificación de la ejecución con el usuario sgra, sin privilegios root.
- Comprobación del estado saludable de ambos contenedores.
- Fijación de las imágenes base mediante digest SHA-256.
- Elaboración del protocolo y la hipótesis del experimento B1.
- Implementación del script de medición en PowerShell.
- Validación de la sintaxis del script y configuración experimental.

**Resultado:** ambas variantes alcanzaron el estado healthy. En las construcciones preliminares se obtuvieron tamaños de 989,81 MB para una etapa y 467,72 MB para multietapa, con una reducción del 52,75 %. Quedan pendientes las mediciones definitivas de las tres repeticiones por variante.