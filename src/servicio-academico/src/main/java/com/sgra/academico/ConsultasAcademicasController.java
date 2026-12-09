package com.sgra.academico;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DataAccessException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.MissingRequestValueException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestController
@Profile("poc")
@RequestMapping("/api/v1/interno")
class ConsultasAcademicasController {
    private final OrigenAcademicoDemo origen;
    private final JdbcTemplate jdbc;

    ConsultasAcademicasController(OrigenAcademicoDemo origen, JdbcTemplate jdbc) {
        this.origen = origen;
        this.jdbc = jdbc;
    }

    @GetMapping("/periodos-academicos")
    ResponseEntity<?> listarPeriodosInstitucionales(
            @RequestHeader(name = "X-Correlacion-Id", required = false) UUID correlacion) {
        return consultar(correlacion, "listarPeriodosInstitucionales", null, null, null, origen::periodos);
    }

    @GetMapping("/estudiantes/{academicoId}/matriculas")
    ResponseEntity<?> consultarMatriculasEstudiante(@PathVariable long academicoId, @RequestParam long periodoId,
            @RequestHeader(name = "X-Correlacion-Id", required = false) UUID correlacion) {
        return consultar(correlacion, "consultarMatriculasEstudiante", academicoId, null, periodoId,
                () -> origen.existeEstudianteYPeriodo(academicoId, periodoId)
                        ? origen.matriculas(academicoId, periodoId)
                        : null);
    }

    @GetMapping("/estudiantes/{academicoId}/contexto-academico")
    ResponseEntity<?> consultarContextoEstudiante(@PathVariable long academicoId, @RequestParam long asignaturaId,
            @RequestParam long periodoId,
            @RequestHeader(name = "X-Correlacion-Id", required = false) UUID correlacion) {
        return consultar(correlacion, "consultarContextoEstudiante", academicoId, asignaturaId, periodoId,
                () -> origen.matriculas(academicoId, periodoId).stream()
                        .filter(item -> item.contexto().asignatura().id() == asignaturaId)
                        .findFirst().map(matricula -> {
                            var datos = origen.asignacion(matricula.contexto())
                                    .<Map<String, Object>>map(
                                            docente -> Map.of("matricula", matricula, "asignacionDocente", docente))
                                    .orElseGet(() -> Map.of("matricula", matricula));
                            return Map.of("datos", datos, "metadatos",
                                    Map.of("origen", "SGA", "fechaObtencion", Instant.now()));
                        }).orElse(null));
    }

    private ResponseEntity<?> consultar(UUID correlacion, String operacion, Long estudiante, Long asignatura,
            Long periodo, Supplier<?> consulta) {
        if (noPositivo(estudiante) || noPositivo(asignatura) || noPositivo(periodo)) {
            return problem(HttpStatus.BAD_REQUEST, "ID_INVALIDO", "Los identificadores deben ser positivos");
        }
        Object respuesta = consulta.get();
        jdbc.update(
                """
                        INSERT INTO consultas_integracion
                            (correlacion_id, operacion, estudiante_academico_id, asignatura_academica_id, periodo_academico_id, resultado)
                        VALUES (?, ?, ?, ?, ?, ?)
                        """,
                correlacion == null ? UUID.randomUUID() : correlacion, operacion, estudiante, asignatura,
                periodo, respuesta == null ? "NO_ENCONTRADO" : "OK");
        return respuesta == null
                ? problem(HttpStatus.NOT_FOUND, "CONTEXTO_NO_ENCONTRADO", "No se encontró el recurso académico")
                : ResponseEntity.ok(respuesta);
    }

    private boolean noPositivo(Long id) {
        return id != null && id <= 0;
    }

    @ExceptionHandler({ MissingRequestValueException.class, MethodArgumentTypeMismatchException.class })
    ResponseEntity<ProblemDetail> parametrosInvalidos() {
        return problem(HttpStatus.BAD_REQUEST, "PARAMETROS_INVALIDOS", "Parámetros de consulta inválidos");
    }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<ProblemDetail> persistenciaNoDisponible() {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "INTEGRACION_NO_DISPONIBLE", "No se pudo registrar la consulta");
    }

    private ResponseEntity<ProblemDetail> problem(HttpStatus status, String codigo, String detail) {
        var problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(java.net.URI.create("urn:sgra:problema:" + codigo.toLowerCase(java.util.Locale.ROOT)));
        problem.setProperty("codigo", codigo);
        return ResponseEntity.status(status).body(problem);
    }
}
