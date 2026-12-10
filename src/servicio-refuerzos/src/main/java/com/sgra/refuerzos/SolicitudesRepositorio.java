package com.sgra.refuerzos;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@Profile("poc")
class SolicitudesRepositorio {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Solicitud(
            long id,
            long solicitanteId,
            long asignaturaId,
            long periodoId,
            long docenteId,
            String tema,
            String motivo,
            List<Long> participantes,
            String estado,
            OffsetDateTime fechaCreacion,
            String comentario) {
    }

    record Nueva(
            long solicitante,
            long estudianteAcademico,
            long asignatura,
            long periodo,
            long docente,
            long docenteAcademico,
            String tema,
            String motivo,
            List<Long> participantes) {
    }

    record Paginacion(
            int page,
            int size,
            long totalElements,
            long totalPages) {
    }

    record Pagina(
            List<Solicitud> items,
            Paginacion paginacion) {
    }

    private final JdbcClient jdbc;

    private static final String CONSULTA = """
            SELECT s.*,
                ARRAY(
                    SELECT p.estudiante_id
                    FROM solicitud_participantes p
                    WHERE p.solicitud_id = s.id
                    ORDER BY p.estudiante_id
                ) AS participantes
            FROM solicitudes_refuerzo s
            """;

    private static final String FILTROS = """
            WHERE (
                (:esDocente = true AND s.docente_id = :cuenta)
                OR
                (:esDocente = false AND (
                    s.solicitante_id = :cuenta
                    OR EXISTS (
                        SELECT 1
                        FROM solicitud_participantes p
                        WHERE p.solicitud_id = s.id
                          AND p.estudiante_id = :cuenta
                    )
                ))
            )
            AND (
                CAST(:asignatura AS bigint) IS NULL
                OR s.asignatura_id = :asignatura
            )
            """;

    SolicitudesRepositorio(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Solicitud insertar(Nueva nueva) {

        String tipoSesion = nueva.participantes().size() > 1
                ? "GRUPAL" : "INDIVIDUAL";

        long id = jdbc.sql("""
                INSERT INTO solicitudes_refuerzo (
                    solicitante_id,
                    estudiante_academico_id,
                    asignatura_id,
                    periodo_academico_id,
                    docente_id,
                    docente_academico_id,
                    tema,
                    motivo,
                    tipo_sesion,
                    modalidad_preferida
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'SIN_PREFERENCIA')
                RETURNING id
                """)
                .params(
                        nueva.solicitante(),
                        nueva.estudianteAcademico(),
                        nueva.asignatura(),
                        nueva.periodo(),
                        nueva.docente(),
                        nueva.docenteAcademico(),
                        nueva.tema(),
                        nueva.motivo(),
                        tipoSesion)
                .query(Long.class)
                .single();

        for (Long participante : nueva.participantes()) {
            jdbc.sql("""
                    INSERT INTO solicitud_participantes (
                        solicitud_id, estudiante_id
                    )
                    VALUES (?, ?)
                    """)
                    .params(id, participante)
                    .update();
        }

        return buscar(id).orElseThrow();
    }

    Optional<Solicitud> buscar(long id) {
        return jdbc.sql(CONSULTA + " WHERE s.id = ?")
                .param(id)
                .query(this::mapear)
                .optional();
    }
    
    Optional<Solicitud> buscarParaActualizar(long id) {
        return jdbc.sql(
            CONSULTA + " WHERE s.id = ? FOR UPDATE OF s")
            .param(id)
            .query(this::mapear)
            .optional();
    }

    Solicitud actualizarEstado(
        long id,
        String estado,
        String comentario) {

    jdbc.sql("""
            UPDATE solicitudes_refuerzo
            SET estado = :estado,
                comentario = :comentario,
                fecha_modificacion = CURRENT_TIMESTAMP
            WHERE id = :id
            """)
            .param("estado", estado)
            .param("comentario", comentario, java.sql.Types.VARCHAR)
            .param("id", id)
            .update();

        return buscar(id).orElseThrow();
    }

    Pagina listar(
            long cuenta,
            boolean esDocente,
            int page,
            int size,
            Long asignatura) {

        long total = filtros(
                "SELECT count(*) FROM solicitudes_refuerzo s "
                        + FILTROS,
                cuenta, esDocente, asignatura)
                .query(Long.class)
                .single();

        var solicitudes = filtros(
                CONSULTA + FILTROS
                        + " ORDER BY s.id DESC"
                        + " LIMIT :size OFFSET :offset",
                cuenta, esDocente, asignatura)
                .param("size", size)
                .param("offset", (long) page * size)
                .query(this::mapear)
                .list();

        return new Pagina(
                solicitudes,
                new Paginacion(
                        page,
                        size,
                        total,
                        Math.ceilDiv(total, size)));
    }

    void guardarEvento(
            UUID mensaje,
            long solicitud,
            UUID correlacion,
            String json) {

        jdbc.sql("""
                INSERT INTO outbox_refuerzos (
                    mensaje_id,
                    solicitud_id,
                    correlacion_id,
                    exchange,
                    routing_key,
                    mensaje
                )
                VALUES (?, ?, ?, 'sgra.events',
                        'solicitud.registrada', CAST(? AS jsonb))
                """)
                .params(mensaje, solicitud, correlacion, json)
                .update();
    }

    private JdbcClient.StatementSpec filtros(
            String sql,
            long cuenta,
            boolean esDocente,
            Long asignatura) {

        return jdbc.sql(sql)
                .param("cuenta", cuenta)
                .param("esDocente", esDocente)
                .param("asignatura", asignatura);
    }

    private Solicitud mapear(ResultSet fila, int indice)
            throws SQLException {

        var participantes = Arrays.stream(
                (Object[]) fila.getArray("participantes").getArray())
                .map(valor -> ((Number) valor).longValue())
                .toList();

        return new Solicitud(
                fila.getLong("id"),
                fila.getLong("solicitante_id"),
                fila.getLong("asignatura_id"),
                fila.getLong("periodo_academico_id"),
                fila.getLong("docente_id"),
                fila.getString("tema"),
                fila.getString("motivo"),
                participantes,
                fila.getString("estado"),
                fila.getObject(
                        "fecha_solicitud", OffsetDateTime.class),
                fila.getString("comentario"));
    }
}