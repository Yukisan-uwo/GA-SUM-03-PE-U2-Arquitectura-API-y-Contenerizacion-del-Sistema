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

## 08/12/2026 — Estructura del repositorio y contrato base

**Participante:** Mera Jumbo Allison Michelle.

**Commits:** `af1f18e` — Crea estructura del repositorio e incorpora el contrato OpenAPI base del FORM-TL-03.

**Actividades realizadas:**

- Revisión del contrato OpenAPI de FORM-TL-03 y de las rutas del API Gateway definidas en la entrega 2.
- Identificación de diferencias entre ambos: rutas de sesiones, ausencia de endpoint de autenticación y dependencias con los servicios Académico y Espacios.
- Propuesta de los tres endpoints de la práctica: POST, GET por id y PATCH de solicitudes.
- Creación de las carpetas `experimentos`, `data`, `analysis` y `docs/api`, e incorporación del contrato base.

**Resultado:** contrato base incorporado y endpoints acordados con el responsable del microservicio.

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

## 10/12/2026 — Pruebas completas, script de análisis y estructura del informe

**Participante:** Mera Jumbo Allison Michelle.

**Commits:**

- [`44bbf92`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/44bbf92) — Incorpora al contrato las respuestas 429, 502 y 504 del Gateway y las reglas de autorización del PATCH.
- [`4618b71`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/4618b71) — Agrega pruebas de acceso ajeno con 403 y aprobación docente a la colección de Postman.
- [`d044c1e`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/d044c1e) — Agrega script de análisis de B1, B2 y B3 y generación de SHA256SUMS.
- [`e3cebb0`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/e3cebb0) — Crea la estructura del informe LaTeX con los 12 apartados y la inserción automática de tablas y figuras.
- [`fadffec`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/fadffec) — Agrega el nombre del docente en la carátula.
- [`c49a768`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/c49a768) — Lee los CSV con utf-8-sig para tolerar el BOM que agrega Export-Csv en PowerShell.

**Actividades realizadas:**

- Incorporación al contrato de las respuestas 429, 502 y 504 del API Gateway y de las reglas de autorización del PATCH.
- Ampliación de la colección de Postman con las cuentas `estudiante.aislamiento.demo` y `docente.demo`: acceso a solicitudes ajenas (403), aprobación por el docente (200) y cambio sobre una solicitud ya aprobada (400).
- Reconstrucción de los contenedores con los cambios de PATCH y seguridad, y ejecución completa de la colección: 35 de 35 pruebas aprobadas.
- Creación del script de análisis que lee los CSV de B1, B2 y B3, comprueba columnas y repeticiones y genera tablas LaTeX, gráficos y un resumen de valores.
- Creación del script que genera y comprueba `data/SHA256SUMS`.
- Creación de la estructura del informe con un archivo por apartado y comandos que insertan automáticamente las tablas y figuras del análisis.

**Problemas resueltos:**

- Al reemplazar el entorno de Postman se borraron las contraseñas locales. Se volvieron a configurar desde el `.env` sin incluirlas en el archivo del repositorio.
- El script de B1 genera el CSV con `Export-Csv`, que en Windows PowerShell agrega un BOM al inicio del archivo. Se cambió la lectura a `utf-8-sig` y se comprobó con un archivo que tiene BOM.

**Resultado:** Contrato y pruebas de Postman completos, script de análisis listo para procesar los datos reales y estructura del informe compilando sin errores.

## 11/12/2026 — Corridas de recuperación de Refuerzos (B2)

**Participante:** Calderón Saltos Joseph Alexander.

**Actividades realizadas:**

- Se reconstruyó y levantó SGRA con Docker Compose. Se comprobó la consulta de control de la solicitud `1` por el Gateway del puerto `18080`.
- Entre las 15:25 y las 15:32, hora de Ecuador, se ejecutaron las cinco corridas: detener PostgreSQL, registrar HTTP y salud de Refuerzos, restaurar la base y medir la recuperación después de terminar Java.
- Se guardaron los CSV originales de la [caída de PostgreSQL](data/b2/b2_caida_bd.csv) y del [reinicio de Refuerzos](data/b2/b2_reinicio.csv), junto con la [salida de consola](evidencias/b2/01-salida-corridas.txt) y la [captura de la quinta corrida](evidencias/b2/02-caida-y-recuperacion.webp).

**Problemas resueltos:**

- El primer intento de autenticación devolvió HTTP 401. Se agregó al script el argumento `--desde-compose` para usar la contraseña demo de la configuración local.

**Resultado:** HTTP 504 con PostgreSQL detenido en las cinco corridas, mientras Refuerzos figuraba `healthy`. El contador de reinicios subió de 0 a 5 y el promedio de recuperación hasta HTTP 200 fue 6,813 s.

## 11/12/2026 — Ejecución experimental B1

**Participante:** Zambrano Párraga Luis Mario.

**Actividades realizadas:**

- Ejecución de una corrida piloto para verificar el funcionamiento del script experimental.
- Preparación del entorno de ejecución con PostgreSQL y Académico activos.
- Ejecución de tres repeticiones por cada variante de construcción.
- Medición de los tiempos de construcción con y sin caché.
- Registro del tamaño de las imágenes y los tiempos de arranque hasta healthy.
- Generación del CSV y conservación de los registros originales.

**Resultado:** se completaron las seis corridas experimentales. La imagen de una etapa obtuvo un tamaño medio de 989,815 MB, mientras que la multietapa obtuvo 467,720 MB, lo que representa una reducción del 52,75 % y confirma la hipótesis planteada.

## 11/12/2026 — Documentación y análisis del experimento B1

**Participante:** Zambrano Párraga Luis Mario.

**Actividades realizadas:**

- Análisis e interpretación de los resultados obtenidos en B1.
- Comparación de los tiempos medios de construcción y arranque.
- Incorporación de dos referencias bibliográficas con DOI.
- Redacción de los objetivos, hipótesis y procedimiento experimental.
- Documentación de los Dockerfiles y sus decisiones de implementación.
- Elaboración de la discusión, amenazas a la validez y conclusión de B1.
- Actualización de la tabla de aportes y declaración de uso de IA.
- Integración de los cambios del informe mediante Git rebase.

**Problemas resueltos:**

- Conflictos en los archivos de protocolo, discusión y conclusiones debido a modificaciones simultáneas.
- Integración de los apartados B1 y B2 sin perder las contribuciones de los integrantes.

**Resultado:** se completaron los apartados individuales del informe LaTeX y se comprobó su incorporación al repositorio.


## 11/12/2026 — Redacción del informe, referencias e integración de resultados de B1 y B2

**Participante:** Mera Jumbo Allison Michelle.

**Commits:**

- [`7e5a7a1`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/7e5a7a1) — Agrega referencias verificadas sobre pruebas de APIs REST y rendimiento de Docker.
- [`644d0a3`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/644d0a3) — Redacta los apartados de contrato, pruebas de Postman, procesamiento de datos, conclusión y declaración de IA.
- [`5a296a3`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/5a296a3) — Agrega al README las instrucciones de pruebas con Postman, análisis y compilación del informe.
- [`cc73e21`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/cc73e21) — Muestra solo la ruta del endpoint en la tabla de B2.
- [`332f1a5`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/332f1a5) — Muestra la variación porcentual con dos decimales y signo menos tipográfico.
- [`6c883f6`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/6c883f6) — Ajusta la declaración de uso de IA.
- [`0f3e92a`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/0f3e92a) — Completa la fila de aportes de Mera.

**Actividades realizadas:**

- Búsqueda de dos referencias de 2022 y 2024 sobre pruebas de APIs REST y rendimiento de Docker, y verificación de sus datos en Crossref.
- Redacción de los apartados de correspondencia con el contrato, pruebas automatizadas en Postman, procesamiento de los datos, conclusión y declaración de uso de IA.
- Incorporación al README de las instrucciones para ejecutar la colección de Postman, el análisis de resultados y la compilación del informe.
- Procesamiento de los datos de B1 y B2 con el script de análisis y compilación del informe con las tablas y figuras generadas, sin errores.
- Verificación en Crossref de las dos referencias aportadas por Mario.

**Problemas resueltos:**

- La tabla de B2 mostraba la URL completa del endpoint, con la dirección y el puerto local, y se salía del margen. Se modificó el script para mostrar solo la ruta.
- La tabla de B1 mostraba la variación porcentual con un decimal, mientras que el texto de resultados usaba dos. Se cambió el script a dos decimales para que coincidan, y se reemplazó el guion por un signo menos tipográfico.
- La tabla de correspondencia no incluía la operación de listado de solicitudes, que sí está en el contrato. Se agregó para que coincida con las cinco operaciones documentadas.

**Resultado:** Apartados propios del informe redactados, resultados de B1 y B2 procesados y el informe compila sin errores. Queda pendiente procesar B3 y generar `SHA256SUMS` cuando lleguen sus datos.

## 11/12/2026 — Primeras corridas definitivas B3

**Participante:** García Sangoquiza Roger Steven.

**Intervalo documentado:** 22:35:07–22:48:35 (UTC−05:00). Delimita las evidencias disponibles, no horas de dedicación continua.

**Actividades realizadas:**

- Comprobación de los servicios saludables y ejecución de las corridas 1 réplica/repetición 1 y 3 réplicas/repetición 1.
- Revisión de los resultados del CSV y de la distribución por destino en los logs de Nginx.
- Captura de evidencias con usuario, equipo y fecha.

**Resultado:** 1000 solicitudes medidas, 20 clientes por corrida y cero errores.

**Evidencias:** `data/b3/crudos/r1-rep1-*`, `data/b3/crudos/r3-rep1-*` y capturas correspondientes en `evidencias/b3/`.

## 12/12/2026 — Finalización de B3 y restauración

**Participante:** García Sangoquiza Roger Steven.

**Intervalo documentado:** 02:53:05–03:17:39 (UTC−05:00). Delimita las evidencias disponibles, no horas de dedicación continua.

**Actividades realizadas:**

- Comprobación de salud y ejecución de 3 réplicas/repetición 2, 1 réplica/repetición 2, 1 réplica/repetición 3 y 3 réplicas/repetición 3.
- Revisión individual y acumulada del CSV y de los destinos registrados por Nginx.
- Captura de evidencias y restauración de una réplica con límite por usuario a 60.

**Resultado:** 2000 solicitudes adicionales sin errores; conjunto final de seis corridas y 3000 solicitudes. Configuración normal restaurada.

**Evidencias:** respaldos de las cuatro corridas en `data/b3/crudos/`, capturas correspondientes en `evidencias/b3/` y `07-restauracion.png`.

**Commit de datos y evidencias:** [`8535d09`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/8535d094b954c19cc93553535312f569353da7f0).


## 12/12/2026 — Fundamentación conceptual y decisiones de despliegue

**Participante:** Zambrano Párraga Luis Mario.

**Actividades realizadas:**

- Revisión de los resultados consolidados de B1, B2 y B3.
- Redacción del objetivo general de la práctica.
- Elaboración de la propuesta de contenerización y despliegue
  para el PFC.
- Análisis de las transparencias de distribución presentes
  en el SGRA.
- Relación entre escalado horizontal, tolerancia a fallos
  y disponibilidad.
- Consulta de dos referencias bibliográficas adicionales
  con DOI verificable.

**Resultado:** se completaron los apartados grupales asignados, fundamentando las decisiones de despliegue en los resultados experimentales obtenidos por el equipo.

## 12/12/2026 — Procesamiento de resultados, integridad de datos e integración final del informe

**Participante:** Mera Jumbo Allison Michelle.

**Commits:**

- [`16528a0`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/16528a0) — Incluye en SHA256SUMS todos los archivos de data, no solo CSV y TXT.
- [`7194074`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/7194074) — Genera tablas, figuras y resumen de B1, B2 y B3 con el script de análisis.
- [`43d32b0`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/43d32b0) — Genera SHA256SUMS de los datos crudos de B1, B2 y B3.
- [`323c9d7`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/323c9d7) — Agrega evidencia de la comprobación de SHA256SUMS.
- [`21a44ae`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/21a44ae) — Integra las referencias de B3 en referencias.bib y elimina el archivo separado.
- [`7c8a755`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/7c8a755) — Reduce el tamaño del índice para que ocupe una sola página.
- [`dcc8e0e`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/dcc8e0e) — Completa la declaración de uso de IA.
- [`8ba0395`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/8ba0395) — Agrega el PDF compilado del informe final.

**Actividades realizadas:**

- Generación con el script de análisis de las tablas, las figuras y el resumen de valores de B1, B2 y B3.
- Generación y comprobación del archivo `data/SHA256SUMS` con el hash de los 53 archivos de datos crudos.
- Verificación en Crossref de las referencias aportadas por Roger, Mario y Joseph, e integración de las de B3 en `referencias.bib`. El informe quedó con 10 referencias, todas citadas.
- Revisión de que los valores citados en los textos de resultados y conclusiones coincidieran con las tablas generadas.
- Grabación de mi parte del video.
- Compilación del informe final y comprobación de que compila sin errores desde un clon limpio del repositorio.

**Problemas resueltos:**

- El script de hashes solo incluía archivos CSV y TXT, por lo que los seis archivos JSON de entorno de B3 habrían quedado sin comprobación. Se modificó para incluir todos los archivos de `data/`.
- Durante una ejecución de Postman, el inicio de sesión del docente respondió 429 por superar el límite de cinco inicios de sesión por minuto del Gateway. Se esperó un minuto antes de volver a ejecutar la colección.
- Al volver a ejecutar el script de análisis, los PDF de las figuras aparecieron como modificados porque Matplotlib guarda la fecha de generación, aunque el contenido era el mismo. Se descartaron esos cambios con `git restore`.
- El índice ocupaba algo más de una página y dejaba una página casi vacía. Se redujo su tamaño de letra.

**Resultado:** Tablas, figuras y `SHA256SUMS` generados a partir de los datos reales, informe final de 19 páginas compilando sin errores desde un clon limpio y PDF publicado en el repositorio.

## 12/12/2026 — Video de demostración y cierre de la práctica

**Participante:** Zambrano Párraga Luis Mario.

**Actividades realizadas:**

- Preparación y grabación de la intervención individual sobre
  la implementación de Refuerzos, el Dockerfile multietapa
  y los resultados del experimento B1.
- Revisión del repositorio y de los requisitos de entrega.
- Documentación de la procedencia del código base importado
  desde la entrega 2 del PFC-SGRA.
- Incorporación de los enlaces a los protocolos experimentales,
  resultados, informe final y evidencias en el README.
- Publicación del video grupal de 6 minutos y 55 segundos
  e incorporación de su enlace al repositorio.
- Comprobación de la entrega del PDF de una página en el SGA.

**Commit:** [`fb51e6a`](https://github.com/Yukisan-uwo/GA-SUM-03-PE-U2-Arquitectura-API-y-Contenerizacion-del-Sistema/commit/fb51e6a).

**Resultado:** documentación y evidencias de la práctica completadas, video publicado y entrega realizada dentro del plazo establecido.

## 12/12/2026 — Correcciones finales y verificación del despliegue

**Participante:** Zambrano Párraga Luis Mario.

**Actividades realizadas:**

- Automatización de la generación de credenciales locales.
- Verificación del despliegue desde un clon limpio.
- Corrección del manejo de HTTP 415.
- Incorporación de pruebas automatizadas para POST y PATCH.
- Comprobación de ambas operaciones con contenido text/plain.
- Actualización de la carátula, protocolo y tabla de aportes.
- Incorporación de evidencias de las verificaciones finales.
- Ejecución de pruebas de regresión mediante Newman:
  16 peticiones HTTP y 35 comprobaciones aprobadas,
  sin fallos, después de corregir el HTTP 415.

**Resultado:** despliegue satisfactorio y respuestas HTTP 415 conforme al contrato OpenAPI, sin modificar los datos experimentales originales.

**Evidencias:** `evidencias/cierre/`.

**Commits:** `df7ebb8` y `31cd7a6`.