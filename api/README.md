# Contrato REST del SGRA

Especificación modular OpenAPI **3.0.3**, versión **1.0.0**.
Referencias: [#47](https://github.com/Yukisan-uwo/PFC-SGRA/issues/47),
[#48](https://github.com/Yukisan-uwo/PFC-SGRA/issues/48) y
[ADR-003](../docs/adr/ADR-003-descomposicion-microservicios.md), todavía propuesto.

El contrato distingue las operaciones implementadas en la prueba de concepto
de los modelos de diseño. La existencia de un componente no acredita una
operación implementada ni la aprobación de las decisiones arquitectónicas.

## Organización

- `openapi-root.yaml`: fuente modular; registra rutas y componentes mediante `$ref`.
- `paths/`: Path Items por dominio; los mapas vacíos no representan endpoints.
- `components/`: esquemas, parámetros, respuestas, ejemplos y seguridad.
- `internal/openapi.yaml`: fuente del contrato REST interno; su consolidado se genera fuera del repositorio.
- `openapi.yaml`: contrato consolidado autónomo; regenerar, no editar manualmente.

## Convenciones propuestas

| Elemento | Regla |
| --- | --- |
| Especificación | OpenAPI 3.0.3; contrato 1.0.0; ruta base `/api/v1` |
| Recursos | Español, plural, minúsculas, kebab-case; no repetir `/api/v1` en paths |
| JSON | camelCase; esquemas PascalCase; enumeraciones MAYUSCULAS_CON_GUION_BAJO |
| Operaciones | operationId único, verbo + recurso en camelCase; tags por dominio |
| Métodos | GET lectura; POST creación/procesamiento; PUT reemplazo; PATCH modificación parcial; DELETE eliminación cuando proceda |
| Transiciones | Acciones explícitas, sujetas a permisos y estado; no borrar historial |
| Filtros | estado, asignaturaId, docenteId, fechaDesde, fechaHasta según operación; limitar al ámbito autorizado |
| Paginación | page=0, size=20, máximo 100; sort=campo,asc o campo,desc; respuesta content, page, size, totalElements, totalPages |
| Fechas | ISO 8601; date YYYY-MM-DD; date-time RFC 3339 con offset; horas locales HH:mm:ss; duración en minutos |
| Errores | Diseño RFC 9457, application/problem+json; type, title, status, detail, instance y extensión codigo; no exponer datos sensibles |
| Seguridad | bearerAuth JWT por defecto; security: [] solo para acceso público explícito; autorización por dominio |
| Trazabilidad | x-microservicio (MS01–MS05), x-requisitos (lista RF), x-estado-implementacion (planificado o implementado) |

Seleccionar códigos HTTP según la operación: 200, 201 (Location cuando
corresponda), 204 sin cuerpo, 400, 401, 403, 404, 409, 413, 415, 422, 429,
500, 502, 503 y 504. No declararlos sin relación con el comportamiento.
Incluir WWW-Authenticate en 401 cuando corresponda.

Las referencias relativas se resuelven desde el archivo que las contiene.
JSON Pointer escapa `/` como `~1` y `~` como `~0`. Registrar cada componente
nuevo en su categoría de la raíz; no fusionar mapas completos mediante `$ref`.
Registrar cada Path Item aprobado de forma explícita, sin presentar ejemplos
didácticos como rutas definitivas ni comandos asíncronos como endpoints REST.

## Operaciones integradas

Base pública: `/api/v1`.

| Método y ruta | operationId |
|---|---|
| POST `/sesiones` | `iniciarSesion` |
| GET `/demo/asignaturas/{id}` | `consultarAsignaturaDemo` |
| GET `/solicitudes/opciones-academicas` | `listarOpcionesAcademicasSolicitud` |
| POST `/solicitudes` | `crearSolicitudRefuerzo` |
| GET `/solicitudes/{solicitudId}` | `consultarSolicitudRefuerzo` |
| GET `/solicitudes` | `listarSolicitudes` |

El inicio de sesión se encuentra implementado provisionalmente en el Gateway. Las demás operaciones externas requieren JWT y rol ESTUDIANTE.

Base interna: `/api/v1/interno`.

| Método y ruta | operationId |
|---|---|
| GET `/periodos-academicos` | `listarPeriodosInstitucionales` |
| GET `/estudiantes/{academicoId}/matriculas` | `consultarMatriculasEstudiante` |
| GET `/estudiantes/{academicoId}/contexto-academico` | `consultarContextoEstudiante` |

Las operaciones internas utilizan autenticación independiente entre servicios.

| Propietario | Externas planificadas | Externas implementadas | Internas planificadas | Internas implementadas |
|---|---:|---:|---:|---:|
| MS01 | 23 | 5 | 2 | 0 |
| MS02 | 11 | 0 | 4 | 0 |
| MS03 | 24 | 1 | 3 | 0 |
| MS04 | 6 | 0 | 1 | 0 |
| MS05 | 0 | 0 | 8 | 3 |
| **Total** | **64** | **6** | **18** | **3** |

En total existen 70 operaciones externas y 21 internas. Las nueve operaciones implementadas cuentan con evidencias de ejecución correspondientes a la prueba de concepto de E2.

Las 82 operaciones restantes permanecen planificadas. Los diseños individuales de `docs/api/` no forman parte de esta raíz E2.

La consulta histórica de asignaturas conserva las respuestas JSON con el campo `codigo`. Las operaciones del recorrido funcional y los errores del Gateway utilizan Problem Details según las respuestas documentadas.

La validación independiente de OpenAPI y las pruebas de concordancia se encuentran documentadas en la issue #106 y en `evidencias/E2/ejecucion/`.


## Componentes reutilizables

Son modelos de intercambio, no estructuras internas de persistencia.

| Archivo | Componentes |
| --- | ---: |
| `components/schemas.yaml` | 138 |
| `components/parameters.yaml` | 36 |
| `components/responses.yaml` | 18 |
| `components/examples.yaml` | 9 |
| `components/security-schemes.yaml` | 1 |
| **Total** | **202** |

El inventario cuenta archivos fuente compartidos. La raíz externa registra
133 esquemas y el consolidado incorpora 134 al resolver una dependencia
transitiva. Los otros cuatro esquemas compartidos se usan solo desde el
contrato interno.

### Distribución por dominio

- MS01: solicitudes, programación, participación, asistencia, cierre,
  recursos, historial y seguimiento.
- MS02: espacios, solicitudes de reserva, reservas, asignaciones y jurisdicciones.
- MS03: cuentas, roles, permisos, autenticación, auditoría, respaldos e identidad visual.
- MS04: registros de notificaciones, intentos de envío y configuración SMTP.
- MS05: referencias académicas adaptadas, matrículas, asignaciones docentes,
  horarios y ocupación institucional, sujetos a la cobertura del SGA.

### Representación de datos

- Identificadores locales: enteros positivos de 64 bits. Los identificadores
  académicos son adaptados por MS05 y no imponen el tipo externo del SGA.
- `ReservaEspacio` distingue `solicitudReservaId` (UUID obligatorio) de
  `reservaId` (int64 positivo, obligatorio pero anulable si no existe reserva
  efectiva). Las consultas y acciones de MS02 bajo
  `/reservas/{solicitudReservaId}` usan el UUID tanto en la solicitud
  pendiente como después de asignar un espacio. No se redefine `reservaId`
  ni se declara un alias `id`.
- `EstadoReserva`: PENDIENTE, CONFIRMADA, RECHAZADA y LIBERADA, conforme
  al diseño de EVT03. Es independiente de `EstadoRefuerzo`.
- `versionProgramacion` identifica el horario; `revisionReserva` es opcional,
  solo de salida y tiene ámbito por solicitud de reserva. Se omite si MS02
  todavía no registró un resultado, sin inventar una revisión.
- `Notificacion.solicitudReservaId` permite referenciar avisos sin reserva
  efectiva; se omite en eventos de otros dominios.
- En el diseño planificado de RF15, `DetalleSolicitudRefuerzo` proyecta la
  `participacionPropia` del estudiante autenticado y `confirmacionPendiente`
  para el horario vigente. El indicador no confirma una asignación física.
  Ambos campos se omiten en la PoC; la vista de asistencia queda reservada
  al docente asignado para consultar las respuestas individuales.
- No trasladar automáticamente envolturas, Outbox o identificadores internos
  de operación a respuestas públicas.
- Paginación mediante `allOf`; modelos de entrada y salida separados;
  archivos mediante multipart y descargas binarias.
- Credenciales de entrada `writeOnly`; ejemplos exclusivamente sintéticos.

Los permisos, las relaciones entre recursos, las transiciones, el trim del
motivo, la disponibilidad y el contenido efectivo de archivos se validan en
los servicios propietarios. CONFIRMADA requiere reserva efectiva y espacio
válido; no es suficiente superar lint. La conversión entre fecha/hora local
y un instante con zona debe acordarse antes de integrar los contratos.

## Responsabilidades

Bryan: operaciones y arquitectura; Khriz: autenticación e implementación;
Belinda: raíz, componentes y bundle; Mario: validación independiente.
Coordinar antes de editar archivos de otro responsable. Los eventos se
documentan por separado; las operaciones internas no se publican automáticamente.
El [ADR-004](../docs/adr/ADR-004-mecanismos-comunicacion.md) registra el
mecanismo de comunicación aceptado; eso no acredita la disponibilidad del
contrato institucional ni la ejecución de los mensajes. De los ocho
mensajes, la PoC conserva `SolicitudRegistrada` en Outbox, sin publicación,
consumo ni entrega de avisos. RabbitMQ está desplegado como infraestructura.

## Validación

Desde la raíz del repositorio, con Node.js y NPM:

```powershell
npx @redocly/cli@2.87.0 lint --extends spec api/openapi-root.yaml
npx @redocly/cli@2.87.0 bundle api/openapi-root.yaml --output api/openapi.yaml
npx @redocly/cli@2.87.0 lint --extends spec api/openapi.yaml
```

Comprobar además claves YAML duplicadas, resolución de referencias,
ejemplos frente a esquemas, conteo de componentes y conservación de
operaciones. La validez estructural no acredita cumplimiento funcional
ni implementación. La concordancia de la PoC se documenta en
[la validación independiente (#106)](../docs/secciones/e2/openapi-validacion.tex).
La [revisión de cobertura (#69)](../docs/secciones/e2-trazabilidad.tex)
contrasta los requisitos y contratos en ambos sentidos y registra las
brechas de diseño e integración. No certifica la implementación de las
operaciones planificadas o el envío de notificaciones.
