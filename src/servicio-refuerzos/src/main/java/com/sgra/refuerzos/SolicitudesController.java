package com.sgra.refuerzos;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.TransactionException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MissingRequestValueException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.dao.DataAccessException;

@RestController
@Profile("poc")
@RequestMapping("/api/v1/solicitudes")
class SolicitudesController {
    record Identidad(long cuenta, long academico) {
    }

    record Entrada(long asignaturaId, String motivo, String tipoSesion, String modalidadPreferida,
            SolicitudesRepositorio.Horario horarioPreferencia, List<Long> participantesAdicionales) {
    }

    private static final Map<String, Identidad> ESTUDIANTES = Map.of(
            "estudiante.demo", new Identidad(101, 501),
            "estudiante.aislamiento.demo", new Identidad(102, 502));
    private static final Map<Long, Long> DOCENTES = Map.of(601L, 8L);
    private static final Set<String> ESTADOS = Set.of("PENDIENTE", "EN_ESPERA_DE_ESPACIO", "ACEPTADA",
            "REPROGRAMADA", "CANCELADA", "REALIZADA", "RECHAZADA");
    private static final Set<String> TIPOS = Set.of("INDIVIDUAL", "GRUPAL");
    private static final Set<String> MODALIDADES = Set.of("PRESENCIAL", "VIRTUAL", "SIN_PREFERENCIA");
    private static final Map<String, String> ORDEN = Map.of("id", "id", "fechaSolicitud", "fecha_solicitud",
            "asignaturaId", "asignatura_id", "estado", "estado", "tipoSesion", "tipo_sesion");

    private final ClienteAcademico academico;
    private final SolicitudesRepositorio repositorio;
    private final RegistroSolicitud registro;

    SolicitudesController(ClienteAcademico academico, SolicitudesRepositorio repositorio, RegistroSolicitud registro) {
        this.academico = academico;
        this.repositorio = repositorio;
        this.registro = registro;
    }

    @GetMapping("/opciones-academicas")
    List<ClienteAcademico.Datos> listarOpcionesAcademicasSolicitud(@AuthenticationPrincipal Jwt token) {
        long estudiante = identidad(token).academico();
        var correlacion = UUID.randomUUID();
        var periodo = academico.periodoVigente(correlacion);
        return academico.matriculas(estudiante, periodo, correlacion).stream()
                .filter(ClienteAcademico.Matricula::vigente)
                .map(matricula -> academico
                        .contexto(estudiante, matricula.contexto().asignatura().id(), periodo, correlacion)
                        .filter(item -> item.matricula().vigente())
                        .orElseThrow(ClienteAcademico::respuestaInvalida))
                .map(item -> item.asignacionDocente() != null && !item.asignacionDocente().vigente()
                        ? new ClienteAcademico.Datos(item.matricula(), null)
                        : item)
                .toList();
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<SolicitudesRepositorio.Solicitud> crearSolicitudRefuerzo(@AuthenticationPrincipal Jwt token,
            @RequestPart("solicitud") Entrada entrada,
            @RequestPart(value = "archivoApoyo", required = false) MultipartFile archivo) {
        var estudiante = identidad(token);
        validar(entrada, archivo);
        var correlacion = UUID.randomUUID();
        var periodo = academico.periodoVigente(correlacion);
        var datos = academico.contexto(estudiante.academico(), entrada.asignaturaId(), periodo, correlacion)
                .filter(contexto -> contexto.matricula().vigente())
                .orElseThrow(() -> ErrorSolicitud.regla("MATRICULA_INVALIDA",
                        "No existe matrícula vigente en la asignatura"));
        var docente = datos.asignacionDocente();
        if (docente == null || !docente.vigente()) {
            throw ErrorSolicitud.regla("DOCENTE_NO_ASIGNADO",
                    "La asignatura no tiene docente vigente para el paralelo");
        }
        Long docenteLocal = DOCENTES.get(docente.docente().id());
        if (docenteLocal == null) {
            throw new ErrorSolicitud(HttpStatus.SERVICE_UNAVAILABLE, "IDENTIDAD_DOCENTE_NO_RESUELTA",
                    "No se pudo vincular el docente institucional a una cuenta del SGRA");
        }
        String modalidad = entrada.modalidadPreferida() == null ? "SIN_PREFERENCIA" : entrada.modalidadPreferida();
        var nueva = new SolicitudesRepositorio.Nueva(estudiante.cuenta(), estudiante.academico(),
                entrada.asignaturaId(),
                periodo.id(), docenteLocal, docente.docente().id(), entrada.motivo().strip(), modalidad,
                entrada.horarioPreferencia());
        var solicitud = registro.registrar(nueva, datos, correlacion);
        return ResponseEntity.created(URI.create("/api/v1/solicitudes/" + solicitud.id())).body(solicitud);
    }

    @GetMapping("/{solicitudId}")
    Map<String, SolicitudesRepositorio.Solicitud> consultarSolicitudRefuerzo(@AuthenticationPrincipal Jwt token,
            @PathVariable long solicitudId) {
        long cuenta = identidad(token).cuenta();
        if (solicitudId <= 0) {
            throw invalida("El identificador de solicitud debe ser positivo");
        }
        var solicitud = repositorio.buscar(solicitudId).orElseThrow(
                () -> new ErrorSolicitud(HttpStatus.NOT_FOUND, "SOLICITUD_NO_ENCONTRADA", "No existe la solicitud"));
        if (solicitud.solicitanteId() != cuenta) {
            throw new ErrorSolicitud(HttpStatus.FORBIDDEN, "ACCESO_DENEGADO", "La solicitud pertenece a otra cuenta");
        }
        return Map.of("solicitud", solicitud);
    }

    @GetMapping
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public SolicitudesRepositorio.Pagina listarSolicitudes(@AuthenticationPrincipal Jwt token,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "fechaSolicitud,desc") String sort,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) Long asignaturaId, @RequestParam(required = false) String tipoSesion) {
        long cuenta = identidad(token).cuenta();
        String[] orden = sort.split(",", -1);
        if (page < 0 || size < 1 || size > 100 || (estado != null && !ESTADOS.contains(estado))
                || (tipoSesion != null && !TIPOS.contains(tipoSesion)) || (asignaturaId != null && asignaturaId <= 0)
                || orden.length != 2 || !ORDEN.containsKey(orden[0]) || !Set.of("asc", "desc").contains(orden[1])) {
            throw invalida("Paginación, filtros u orden inválidos");
        }
        return repositorio.listar(cuenta, page, size, estado, asignaturaId, tipoSesion, ORDEN.get(orden[0]), orden[1]);
    }

    private Identidad identidad(Jwt token) {
        var identidad = token.getSubject() == null ? null : ESTUDIANTES.get(token.getSubject());
        if (identidad == null) {
            throw new ErrorSolicitud(HttpStatus.FORBIDDEN, "IDENTIDAD_NO_VINCULADA",
                    "La cuenta no tiene una vinculación académica de demostración");
        }
        return identidad;
    }

    private void validar(Entrada entrada, MultipartFile archivo) {
        var horario = entrada.horarioPreferencia();
        String motivo = entrada.motivo() == null ? "" : entrada.motivo().strip();
        if (entrada.asignaturaId() <= 0 || entrada.tipoSesion() == null || !TIPOS.contains(entrada.tipoSesion())
                || horario == null || horario.fecha() == null || horario.horaInicio() == null
                || horario.horaFin() == null
                || !horario.horaFin().isAfter(horario.horaInicio())
                || (entrada.modalidadPreferida() != null && !MODALIDADES.contains(entrada.modalidadPreferida()))) {
            throw invalida("Asignatura, tipo, modalidad u horario de preferencia inválidos");
        }
        if (motivo.codePointCount(0, motivo.length()) < 10) {
            throw ErrorSolicitud.regla("MOTIVO_INVALIDO", "El motivo debe contener al menos diez caracteres");
        }
        if (archivo != null) {
            if (archivo.getSize() > 10_000_000) {
                throw new ErrorSolicitud(HttpStatus.CONTENT_TOO_LARGE, "ARCHIVO_DEMASIADO_GRANDE",
                        "El archivo supera 10 MB");
            }
            throw ErrorSolicitud.regla("ADJUNTOS_FUERA_DE_ALCANCE", "El almacenamiento de adjuntos no está integrado");
        }
        if ("GRUPAL".equals(entrada.tipoSesion())
                || (entrada.participantesAdicionales() != null && !entrada.participantesAdicionales().isEmpty())) {
            throw ErrorSolicitud.regla("GRUPOS_FUERA_DE_ALCANCE",
                    "Esta demostración solo admite solicitudes individuales");
        }
    }

    @ExceptionHandler(ErrorSolicitud.class)
    ResponseEntity<ProblemDetail> problema(ErrorSolicitud error) {
        var detalle = ProblemDetail.forStatusAndDetail(error.estado, error.getMessage());
        detalle.setType(URI.create("urn:sgra:problema:" + error.codigo.toLowerCase(java.util.Locale.ROOT)));
        detalle.setProperty("codigo", error.codigo);
        return ResponseEntity.status(error.estado).body(detalle);
    }

    @ExceptionHandler({ MissingServletRequestPartException.class, MissingRequestValueException.class,
            HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class })
    ResponseEntity<ProblemDetail> entradaInvalida() {
        return problema(invalida("La solicitud no cumple el formato requerido"));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ProblemDetail> solicitudDemasiadoGrande() {
        return problema(new ErrorSolicitud(HttpStatus.CONTENT_TOO_LARGE, "ARCHIVO_DEMASIADO_GRANDE",
                "La carga multipart supera el tamaño configurado"));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<ProblemDetail> tipoNoSoportado() {
        return problema(new ErrorSolicitud(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "TIPO_CONTENIDO_NO_SOPORTADO",
                "Se requiere multipart/form-data con una parte solicitud application/json"));
    }

    @ExceptionHandler({DataAccessException.class, TransactionException.class})
    ResponseEntity<ProblemDetail> persistenciaNoDisponible() {
        return problema(new ErrorSolicitud(HttpStatus.SERVICE_UNAVAILABLE, "PERSISTENCIA_NO_DISPONIBLE",
                "No se pudo completar la operación de persistencia"));
    }

    private ErrorSolicitud invalida(String detalle) {
        return new ErrorSolicitud(HttpStatus.BAD_REQUEST, "SOLICITUD_INVALIDA", detalle);
    }
}
