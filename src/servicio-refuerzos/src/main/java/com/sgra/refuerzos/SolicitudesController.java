package com.sgra.refuerzos;

import java.net.URI;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;

import com.fasterxml.jackson.annotation.JsonAnySetter;

import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.HttpMediaTypeNotSupportedException;

@RestController
@Profile("poc")
@RequestMapping("/api/v1/solicitudes")
class SolicitudesController {

    record Identidad(long cuenta, long academico) {
    }

    record Entrada(
            long asignaturaId,
            long periodoId,
            long docenteId,
            String tema,
            String motivo,
            List<Long> participantes) {

        @JsonAnySetter
        public void campoDesconocido(String nombre, Object valor) {
            throw new IllegalArgumentException(
                    "Campo no permitido: " + nombre);
        }
    }
    record CambioEstado(
        String estado,
        String comentario) {

        }
        private static final Set<String> ESTADOS_MODIFICABLES =
                Set.of(
                        "APROBADA",
                        "RECHAZADA",
                        "OBSERVADA",
                        "CANCELADA");


    private static final Map<String, Identidad> ESTUDIANTES = Map.of(
            "estudiante.demo", new Identidad(101, 501),
            "estudiante.aislamiento.demo", new Identidad(102, 502));

    private static final Map<Long, Long> CUENTAS_ACADEMICAS = Map.of(
            101L, 501L,
            102L, 502L);

    private static final Map<Long, Long> DOCENTES = Map.of(
            601L, 8L);

    private final ClienteAcademico academico;
    private final SolicitudesRepositorio repositorio;
    private final RegistroSolicitud registro;

    SolicitudesController(
            ClienteAcademico academico,
            SolicitudesRepositorio repositorio,
            RegistroSolicitud registro) {

        this.academico = academico;
        this.repositorio = repositorio;
        this.registro = registro;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<SolicitudesRepositorio.Solicitud> crearSolicitudRefuerzo(
            @AuthenticationPrincipal Jwt token,
            @RequestBody Entrada entrada) {

        var estudiante = identidad(token);

        validarEntrada(entrada, estudiante.cuenta());

        var correlacion = UUID.randomUUID();
        var periodo = academico.periodoVigente(correlacion);

        if (entrada.periodoId() != periodo.id()) {
            throw invalida("El periodo académico no está vigente");
        }

        var datos = academico.contexto(
                        estudiante.academico(),
                        entrada.asignaturaId(),
                        periodo,
                        correlacion)
                .orElseThrow(() -> noEncontrada(
                        "No existe el contexto académico solicitado"));

        if (!datos.matricula().vigente()) {
            throw invalida(
                    "El solicitante no tiene matrícula vigente");
        }

        var docente = datos.asignacionDocente();

        if (docente == null || !docente.vigente()) {
            throw invalida(
                    "No existe un docente asignado a la asignatura");
        }

        Long docenteLocal = DOCENTES.get(docente.docente().id());

        if (docenteLocal == null
                || docenteLocal.longValue() != entrada.docenteId()) {

            throw invalida(
                    "El docente no corresponde a la asignatura");
        }

        // Comprobar las matrículas de todos los participantes.
        for (Long participante : entrada.participantes()) {

            if (participante == estudiante.cuenta()) {
                continue;
            }

            Long idAcademico = CUENTAS_ACADEMICAS.get(participante);

            if (idAcademico == null) {
                throw noEncontrada(
                        "No existe el participante " + participante);
            }

            var contextoParticipante = academico.contexto(
                            idAcademico,
                            entrada.asignaturaId(),
                            periodo,
                            correlacion)
                    .orElseThrow(() -> noEncontrada(
                            "No existe la matrícula del participante "
                                    + participante));

            if (!contextoParticipante.matricula().vigente()) {
                throw invalida(
                        "El participante no tiene matrícula vigente");
            }

            if (!datos.matricula().contexto().equals(
                    contextoParticipante.matricula().contexto())) {

                throw invalida(
                        "Los participantes deben pertenecer "
                                + "al mismo curso y paralelo");
            }
        }

        var nueva = new SolicitudesRepositorio.Nueva(
                estudiante.cuenta(),
                estudiante.academico(),
                entrada.asignaturaId(),
                periodo.id(),
                docenteLocal,
                docente.docente().id(),
                entrada.tema(),
                entrada.motivo(),
                entrada.participantes());

        var solicitud = registro.registrar(
                nueva, datos, correlacion);

        return ResponseEntity.created(
                        URI.create("/api/v1/solicitudes/"
                                + solicitud.id()))
                .body(solicitud);
    }

    @GetMapping("/{id}")
    SolicitudesRepositorio.Solicitud consultarSolicitudRefuerzo(
            @AuthenticationPrincipal Jwt token,
            @PathVariable("id") long id) {

        long cuenta = identidad(token).cuenta();

        if (id <= 0) {
            throw invalida(
                    "El identificador debe ser positivo");
        }

        var solicitud = repositorio.buscar(id)
                .orElseThrow(() -> noEncontrada(
                        "No existe la solicitud indicada"));

        if (solicitud.solicitanteId() != cuenta
                && !solicitud.participantes().contains(cuenta)) {

            throw new ErrorSolicitud(
                    HttpStatus.FORBIDDEN,
                    "ACCESO_DENEGADO",
                    "No tiene acceso a esta solicitud");
        }

        return solicitud;
    }
    
    @PatchMapping(
        value = "/{id}",
        consumes = MediaType.APPLICATION_JSON_VALUE)
    @Transactional
    public SolicitudesRepositorio.Solicitud actualizarEstadoSolicitud(
            @AuthenticationPrincipal Jwt token,
            @PathVariable("id") long id,
            @RequestBody CambioEstado cambio) {

        if (token == null) {
            throw new ErrorSolicitud(
                    HttpStatus.UNAUTHORIZED,
                    "NO_AUTENTICADO",
                    "Se requiere un token JWT válido");
        }

        if (id <= 0) {
            throw invalida(
                    "El identificador debe ser positivo");
        }

        if (cambio == null
                || cambio.estado() == null
                || !ESTADOS_MODIFICABLES.contains(cambio.estado())) {

            throw invalida(
                    "El estado solicitado no es válido");
        }

        if (cambio.comentario() != null
                && !textoValido(cambio.comentario(), 500)) {

            throw invalida(
                    "El comentario debe contener entre 1 y 500 caracteres");
        }

        var solicitud = repositorio.buscarParaActualizar(id)
                .orElseThrow(() -> noEncontrada(
                        "No existe la solicitud indicada"));

        var roles = token.getClaimAsStringList("roles");

        boolean autorizado = false;

        if ("CANCELADA".equals(cambio.estado())) {

            if (roles != null && roles.contains("ESTUDIANTE")) {
                autorizado = identidad(token).cuenta()
                        == solicitud.solicitanteId();
            }

        } else {

            autorizado = roles != null
                    && roles.contains("DOCENTE")
                    && "docente.demo".equals(token.getSubject())
                    && solicitud.docenteId() == 8;
        }

        if (!autorizado) {
            throw new ErrorSolicitud(
                    HttpStatus.FORBIDDEN,
                    "ACCESO_DENEGADO",
                    "No tiene permiso para realizar esta transición");
        }

        if (!"PENDIENTE".equals(solicitud.estado())) {
            throw invalida(
                    "Solo se pueden modificar solicitudes pendientes");
        }

        return repositorio.actualizarEstado(
                id,
                cambio.estado(),
                cambio.comentario());
    }
    
    @GetMapping
    @Transactional(
            readOnly = true,
            isolation = Isolation.REPEATABLE_READ)
    SolicitudesRepositorio.Pagina listarSolicitudes(
            @AuthenticationPrincipal Jwt token,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Long asignaturaId) {

        if (token == null) {
            throw new ErrorSolicitud(
                    HttpStatus.UNAUTHORIZED,
                    "NO_AUTENTICADO",
                    "Se requiere un token JWT válido");
        }

        var roles = token.getClaimAsStringList("roles");

        boolean esDocente = roles != null
                && roles.contains("DOCENTE");

        long cuenta;

        if (esDocente) {
            if (!"docente.demo".equals(token.getSubject())) {
                throw new ErrorSolicitud(
                        HttpStatus.FORBIDDEN,
                        "ACCESO_DENEGADO",
                        "Docente no vinculado al sistema");
            }
            cuenta = 8L;
        } else {
            cuenta = identidad(token).cuenta();
        }

        if (page < 0 || size < 1 || size > 100
                || (asignaturaId != null && asignaturaId <= 0)) {

            throw invalida("Parámetros de consulta inválidos");
        }

        if (asignaturaId != null) {

            var correlacion = UUID.randomUUID();
            var periodo = academico.periodoVigente(correlacion);

            boolean accesible;

            if (esDocente) {
                accesible = CUENTAS_ACADEMICAS.values()
                        .stream()
                        .anyMatch(estudianteId -> academico.contexto(
                                estudianteId,
                                asignaturaId,
                                periodo,
                                correlacion)
                                .filter(datos ->
                                        datos.matricula().vigente())
                                .map(ClienteAcademico.Datos::asignacionDocente)
                                .filter(docente -> docente.vigente())
                                .map(docente -> DOCENTES.get(
                                        docente.docente().id()))
                                .filter(id -> id == cuenta)
                                .isPresent());
            } else {
                accesible = academico.contexto(
                        identidad(token).academico(),
                        asignaturaId,
                        periodo,
                        correlacion)
                        .filter(datos -> datos.matricula().vigente())
                        .isPresent();
            }

            if (!accesible) {
                throw noEncontrada(
                        "La asignatura no existe o no es accesible");
            }
        }

        return repositorio.listar(
                cuenta, esDocente, page, size, asignaturaId);
    }

    @GetMapping("/opciones-academicas")
    List<ClienteAcademico.Datos> listarOpcionesAcademicasSolicitud(
            @AuthenticationPrincipal Jwt token) {

        long estudiante = identidad(token).academico();

        var correlacion = UUID.randomUUID();
        var periodo = academico.periodoVigente(correlacion);

        return academico.matriculas(
                        estudiante, periodo, correlacion)
                .stream()
                .filter(ClienteAcademico.Matricula::vigente)
                .map(matricula -> academico.contexto(
                                estudiante,
                                matricula.contexto().asignatura().id(),
                                periodo,
                                correlacion)
                        .filter(item -> item.matricula().vigente())
                        .orElseThrow(
                                ClienteAcademico::respuestaInvalida))
                .map(item -> item.asignacionDocente() != null
                        && !item.asignacionDocente().vigente()
                        ? new ClienteAcademico.Datos(
                                item.matricula(), null)
                        : item)
                .toList();
    }

    private Identidad identidad(Jwt token) {

        if (token == null) {
            throw new ErrorSolicitud(
                    HttpStatus.UNAUTHORIZED,
                    "NO_AUTENTICADO",
                    "Se requiere un token JWT válido");
        }

        var identidad = token.getSubject() == null
                ? null : ESTUDIANTES.get(token.getSubject());

        if (identidad == null) {
            throw new ErrorSolicitud(
                    HttpStatus.FORBIDDEN,
                    "IDENTIDAD_NO_VINCULADA",
                    "La cuenta no tiene vinculación académica");
        }

        return identidad;
    }

    private void validarEntrada(
            Entrada entrada, long solicitante) {

        if (entrada == null
                || entrada.asignaturaId() <= 0
                || entrada.periodoId() <= 0
                || entrada.docenteId() <= 0) {

            throw invalida(
                    "Asignatura, periodo o docente inválidos");
        }

        if (!textoValido(entrada.tema(), 200)) {
            throw invalida(
                    "El tema debe contener entre 1 y 200 caracteres");
        }

        if (!textoValido(entrada.motivo(), 1000)) {
            throw invalida(
                    "El motivo debe contener entre 1 y 1000 caracteres");
        }

        var participantes = entrada.participantes();

        if (participantes == null || participantes.isEmpty()
                || participantes.stream()
                    .anyMatch(id -> id == null || id <= 0)) {

            throw invalida(
                    "Debe indicar participantes válidos");
        }

        if (new HashSet<>(participantes).size()
                != participantes.size()) {

            throw invalida(
                    "No se permiten participantes duplicados");
        }

        if (!participantes.contains(solicitante)) {
            throw invalida(
                    "El solicitante debe constar entre los participantes");
        }
    }

    private boolean textoValido(String texto, int maximo) {
        return texto != null
                && !texto.isBlank()
                && texto.codePointCount(0, texto.length()) <= maximo;
    }

    @ExceptionHandler(ErrorSolicitud.class)
    ResponseEntity<Map<String, Object>> problema(
            ErrorSolicitud error,
            HttpServletRequest request) {

        return ResponseEntity.status(error.estado)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "timestamp", Instant.now().toString(),
                        "status", error.estado.value(),
                        "error", error.estado.getReasonPhrase(),
                        "message", error.getMessage(),
                        "path", request.getRequestURI()));
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class
    })
    ResponseEntity<Map<String, Object>> entradaInvalida(
            HttpServletRequest request) {

        return problema(
                invalida("La solicitud no cumple el formato requerido"),
                request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<Map<String, Object>> tipoNoSoportado(
            HttpServletRequest request) {

        return problema(new ErrorSolicitud(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "TIPO_CONTENIDO_NO_SOPORTADO",
                "Se requiere application/json"), request);
    }

    @ExceptionHandler({
            DataAccessException.class,
            TransactionException.class
    })
    ResponseEntity<Map<String, Object>> persistenciaNoDisponible(
            HttpServletRequest request) {

        return problema(new ErrorSolicitud(
                HttpStatus.SERVICE_UNAVAILABLE,
                "PERSISTENCIA_NO_DISPONIBLE",
                "No se pudo completar la operación de persistencia"),
                request);
    }

    private ErrorSolicitud invalida(String detalle) {
        return new ErrorSolicitud(
                HttpStatus.BAD_REQUEST,
                "SOLICITUD_INVALIDA",
                detalle);
    }

    private ErrorSolicitud noEncontrada(String detalle) {
        return new ErrorSolicitud(
                HttpStatus.NOT_FOUND,
                "RECURSO_NO_ENCONTRADO",
                detalle);
    }
}