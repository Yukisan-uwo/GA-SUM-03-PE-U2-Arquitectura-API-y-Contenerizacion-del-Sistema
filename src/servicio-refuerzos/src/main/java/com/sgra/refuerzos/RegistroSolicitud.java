package com.sgra.refuerzos;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
@Profile("poc")
class RegistroSolicitud {

    record ContextoEvento(
            long asignaturaId,
            String asignaturaNombre,
            long docenteId,
            String docenteNombre,
            String tipoSesion,
            Object programacion) {
    }

    record DatosEvento(
            long solicitudId,
            long solicitanteId,
            int revisionRefuerzo,
            String estado,
            ContextoEvento contexto,
            List<Long> destinatariosIds) {
    }

    record Evento(
            UUID mensajeId,
            String tipo,
            int versionEsquema,
            String productor,
            String fechaEmision,
            UUID correlacionId,
            UUID causacionId,
            DatosEvento datos) {
    }

    private final SolicitudesRepositorio repositorio;
    private final ObjectMapper json;

    RegistroSolicitud(
            SolicitudesRepositorio repositorio,
            ObjectMapper json) {

        this.repositorio = repositorio;
        this.json = json;
    }

    @Transactional
    public SolicitudesRepositorio.Solicitud registrar(
            SolicitudesRepositorio.Nueva nueva,
            ClienteAcademico.Datos datos,
            UUID correlacion) {

        var solicitud = repositorio.insertar(nueva);

        var docente = datos.asignacionDocente().docente();

        String tipoSesion = solicitud.participantes().size() > 1
                ? "GRUPAL" : "INDIVIDUAL";

        var contexto = new ContextoEvento(
                solicitud.asignaturaId(),
                datos.matricula().contexto().asignatura().nombre(),
                solicitud.docenteId(),
                docente.nombres() + " " + docente.apellidos(),
                tipoSesion,
                null);

        var destinatarios = Stream.concat(
                Stream.of(solicitud.docenteId()),
                solicitud.participantes().stream())
                .distinct()
                .toList();

        var evento = new Evento(
                UUID.randomUUID(),
                "SolicitudRegistrada",
                1,
                "MS01",
                solicitud.fechaCreacion().toInstant().toString(),
                correlacion,
                null,
                new DatosEvento(
                        solicitud.id(),
                        solicitud.solicitanteId(),
                        1,
                        solicitud.estado(),
                        contexto,
                        destinatarios));

        repositorio.guardarEvento(
                evento.mensajeId(),
                solicitud.id(),
                correlacion,
                json.writeValueAsString(evento));

        return solicitud;
    }
}