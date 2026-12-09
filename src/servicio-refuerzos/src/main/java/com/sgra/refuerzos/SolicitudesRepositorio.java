package com.sgra.refuerzos;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonFormat;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@Profile("poc")
class SolicitudesRepositorio {
    record Horario(LocalDate fecha,
            @JsonFormat(pattern = "HH:mm:ss") LocalTime horaInicio,
            @JsonFormat(pattern = "HH:mm:ss") LocalTime horaFin) {
    }

    record Solicitud(long id, long solicitanteId, long asignaturaId, long docenteId, String motivo,
            String tipoSesion, String modalidadPreferida, Horario horarioPreferencia, String estado,
            OffsetDateTime fechaSolicitud) {
    }

    record Nueva(long solicitante, long estudianteAcademico, long asignatura, long periodo, long docente,
            long docenteAcademico, String motivo, String modalidad, Horario horario) {
    }

    record Pagina(List<Solicitud> content, int page, int size, long totalElements, long totalPages) {
    }

    private final JdbcClient jdbc;
    private static final String FILTROS = """
            WHERE solicitante_id = :solicitante
              AND (CAST(:estado AS text) IS NULL OR estado = :estado)
              AND (CAST(:asignatura AS bigint) IS NULL OR asignatura_id = :asignatura)
              AND (CAST(:tipo AS text) IS NULL OR tipo_sesion = :tipo)
            """;

    SolicitudesRepositorio(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Solicitud insertar(Nueva nueva) {
        return jdbc.sql("""
                INSERT INTO solicitudes_refuerzo (solicitante_id, estudiante_academico_id, asignatura_id,
                    periodo_academico_id, docente_id, docente_academico_id, motivo, tipo_sesion,
                    modalidad_preferida, fecha_preferencia, hora_inicio, hora_fin)
                VALUES (?, ?, ?, ?, ?, ?, ?, 'INDIVIDUAL', ?, ?, ?, ?) RETURNING *
                """).params(nueva.solicitante(), nueva.estudianteAcademico(), nueva.asignatura(), nueva.periodo(),
                nueva.docente(), nueva.docenteAcademico(), nueva.motivo(), nueva.modalidad(), nueva.horario().fecha(),
                nueva.horario().horaInicio(), nueva.horario().horaFin())
                .query(this::mapear).single();
    }

    void guardarEvento(UUID mensaje, long solicitud, UUID correlacion, String json) {
        jdbc.sql("""
                INSERT INTO outbox_refuerzos (mensaje_id, solicitud_id, correlacion_id, exchange, routing_key, mensaje)
                VALUES (?, ?, ?, 'sgra.events', 'solicitud.registrada', CAST(? AS jsonb))
                """).params(mensaje, solicitud, correlacion, json).update();
    }

    Optional<Solicitud> buscar(long id) {
        return jdbc.sql("SELECT * FROM solicitudes_refuerzo WHERE id = ?")
                .param(id).query(this::mapear).optional();
    }

    Pagina listar(long solicitante, int page, int size, String estado, Long asignatura, String tipo,
            String columna, String direccion) {
        long total = filtros("SELECT count(*) FROM solicitudes_refuerzo " + FILTROS, solicitante, estado, asignatura,
                tipo)
                .query(Long.class).single();
        var filas = filtros("SELECT * FROM solicitudes_refuerzo " + FILTROS
                + " ORDER BY " + columna + " " + direccion + ", id " + direccion + " LIMIT :size OFFSET :offset",
                solicitante, estado, asignatura, tipo).param("size", size).param("offset", (long) page * size)
                .query(this::mapear).list();
        return new Pagina(filas, page, size, total, Math.ceilDiv(total, size));
    }

    private JdbcClient.StatementSpec filtros(String sql, long solicitante, String estado, Long asignatura,
            String tipo) {
        return jdbc.sql(sql).param("solicitante", solicitante).param("estado", estado)
                .param("asignatura", asignatura).param("tipo", tipo);
    }

    private Solicitud mapear(ResultSet fila, int indice) throws SQLException {
        var horario = new Horario(fila.getObject("fecha_preferencia", LocalDate.class),
                fila.getObject("hora_inicio", LocalTime.class), fila.getObject("hora_fin", LocalTime.class));
        return new Solicitud(fila.getLong("id"), fila.getLong("solicitante_id"), fila.getLong("asignatura_id"),
                fila.getLong("docente_id"), fila.getString("motivo"), fila.getString("tipo_sesion"),
                fila.getString("modalidad_preferida"), horario, fila.getString("estado"),
                fila.getObject("fecha_solicitud", OffsetDateTime.class));
    }
}
