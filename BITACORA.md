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