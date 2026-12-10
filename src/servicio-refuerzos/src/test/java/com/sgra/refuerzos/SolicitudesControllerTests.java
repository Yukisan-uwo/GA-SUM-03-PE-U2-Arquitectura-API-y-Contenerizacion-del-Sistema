package com.sgra.refuerzos;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SolicitudesControllerTests {

    private final ClienteAcademico academico =
            mock(ClienteAcademico.class);

    private final SolicitudesRepositorio repositorio =
            mock(SolicitudesRepositorio.class);

    private final RegistroSolicitud registro =
            mock(RegistroSolicitud.class);

    private final SolicitudesController controller =
            new SolicitudesController(
                    academico, repositorio, registro);

    private final Jwt token = Jwt.withTokenValue("test")
            .header("alg", "HS256")
            .subject("estudiante.demo")
            .build();

    private final ClienteAcademico.Periodo periodo =
            new ClienteAcademico.Periodo(
                    701, "Periodo vigente", true);

    private final ClienteAcademico.Contexto contexto =
            new ClienteAcademico.Contexto(
                    new ClienteAcademico.Asignatura(
                            15, "Algoritmos"),
                    periodo,
                    "7",
                    "A");

    @Test
    void registraSolicitudIndividualCorrectamente() {

        prepararAcademico(501L);

        when(registro.registrar(any(), any(), any()))
                .thenReturn(solicitud(101, List.of(101L)));

        var respuesta = controller.crearSolicitudRefuerzo(
                token, entrada(List.of(101L)));

        assertThat(respuesta.getStatusCode())
                .isEqualTo(HttpStatus.CREATED);

        assertThat(respuesta.getBody().estado())
                .isEqualTo("PENDIENTE");

        assertThat(respuesta.getHeaders().getLocation().toString())
                .isEqualTo("/api/v1/solicitudes/25");

        verify(registro).registrar(any(), any(), any());
    }

    @Test
    void registraSolicitudGrupalConMatriculasValidas() {

        prepararAcademico(501L);
        prepararAcademico(502L);

        when(registro.registrar(any(), any(), any()))
                .thenReturn(
                        solicitud(101, List.of(101L, 102L)));

        var respuesta = controller.crearSolicitudRefuerzo(
                token, entrada(List.of(101L, 102L)));

        assertThat(respuesta.getStatusCode())
                .isEqualTo(HttpStatus.CREATED);

        assertThat(respuesta.getBody().participantes())
                .containsExactly(101L, 102L);

        verify(academico).contexto(
                eq(502L), eq(15L), eq(periodo), any());
    }

    @Test
    void rechazaParticipantesDuplicados() {

        assertThatThrownBy(() ->
                controller.crearSolicitudRefuerzo(
                        token, entrada(List.of(101L, 101L))))
                .isInstanceOfSatisfying(
                        ErrorSolicitud.class,
                        error -> assertThat(error.estado)
                                .isEqualTo(HttpStatus.BAD_REQUEST));

        verifyNoInteractions(academico, registro);
    }

    @Test
    void rechazaSolicitudSinElSolicitante() {

        assertThatThrownBy(() ->
                controller.crearSolicitudRefuerzo(
                        token, entrada(List.of(102L))))
                .isInstanceOfSatisfying(
                        ErrorSolicitud.class,
                        error -> assertThat(error.estado)
                                .isEqualTo(HttpStatus.BAD_REQUEST));

        verifyNoInteractions(academico, registro);
    }

    @Test
    void rechazaSolicitudSinMatricula() {

        when(academico.periodoVigente(any()))
                .thenReturn(periodo);

        when(academico.contexto(
                eq(501L), eq(15L), eq(periodo), any()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                controller.crearSolicitudRefuerzo(
                        token, entrada(List.of(101L))))
                .isInstanceOfSatisfying(
                        ErrorSolicitud.class,
                        error -> assertThat(error.estado)
                                .isEqualTo(HttpStatus.NOT_FOUND));

        verifyNoInteractions(registro);
    }

    @Test
    void consultaSolicitudPropia() {

        when(repositorio.buscar(25))
                .thenReturn(Optional.of(
                        solicitud(101, List.of(101L))));

        var resultado = controller.consultarSolicitudRefuerzo(
                token, 25);

        assertThat(resultado.id()).isEqualTo(25);
        assertThat(resultado.solicitanteId()).isEqualTo(101);
    }

    @Test
    void deniegaConsultaDeOtraCuenta() {

        when(repositorio.buscar(25))
                .thenReturn(Optional.of(
                        solicitud(102, List.of(102L))));

        assertThatThrownBy(() ->
                controller.consultarSolicitudRefuerzo(token, 25))
                .isInstanceOfSatisfying(
                        ErrorSolicitud.class,
                        error -> assertThat(error.estado)
                                .isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void rechazaIdentificadorInvalido() {

        assertThatThrownBy(() ->
                controller.consultarSolicitudRefuerzo(token, 0))
                .isInstanceOfSatisfying(
                        ErrorSolicitud.class,
                        error -> assertThat(error.estado)
                                .isEqualTo(HttpStatus.BAD_REQUEST));

        verifyNoInteractions(repositorio);
    }

    @Test
    void consultaSolicitudInexistente() {

        when(repositorio.buscar(999))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                controller.consultarSolicitudRefuerzo(token, 999))
                .isInstanceOfSatisfying(
                        ErrorSolicitud.class,
                        error -> assertThat(error.estado)
                                .isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void permiteCancelarSolicitudPropia() {

        var tokenEstudiante = Jwt.withTokenValue("test")
                .header("alg", "HS256")
                .subject("estudiante.demo")
                .claim("roles", List.of("ESTUDIANTE"))
                .build();

        var pendiente = solicitud(101, List.of(101L));

        var cancelada = new SolicitudesRepositorio.Solicitud(
                25, 101, 15, 701, 8,
                pendiente.tema(),
                pendiente.motivo(),
                List.of(101L),
                "CANCELADA",
                pendiente.fechaCreacion(),
                "Ya no necesito el refuerzo");

        when(repositorio.buscarParaActualizar(25))
                .thenReturn(Optional.of(pendiente));

        when(repositorio.actualizarEstado(
                25, "CANCELADA", "Ya no necesito el refuerzo"))
                .thenReturn(cancelada);

        var resultado = controller.actualizarEstadoSolicitud(
                tokenEstudiante,
                25,
                new SolicitudesController.CambioEstado(
                        "CANCELADA",
                        "Ya no necesito el refuerzo"));

        assertThat(resultado.estado())
                .isEqualTo("CANCELADA");

        verify(repositorio).actualizarEstado(
                25, "CANCELADA", "Ya no necesito el refuerzo");
    }

    @Test
    void impideCancelarSolicitudAjena() {

        var tokenEstudiante = Jwt.withTokenValue("test")
                .header("alg", "HS256")
                .subject("estudiante.demo")
                .claim("roles", List.of("ESTUDIANTE"))
                .build();

        when(repositorio.buscarParaActualizar(25))
                .thenReturn(Optional.of(
                        solicitud(102, List.of(102L))));

        assertThatThrownBy(() ->
                controller.actualizarEstadoSolicitud(
                        tokenEstudiante,
                        25,
                        new SolicitudesController.CambioEstado(
                                "CANCELADA", null)))
                .isInstanceOfSatisfying(
                        ErrorSolicitud.class,
                        error -> assertThat(error.estado)
                                .isEqualTo(HttpStatus.FORBIDDEN));

        verify(repositorio, never())
                .actualizarEstado(anyLong(), any(), any());
    }

    @Test
    void impideAprobacionPorEstudiante() {

        var tokenEstudiante = Jwt.withTokenValue("test")
                .header("alg", "HS256")
                .subject("estudiante.demo")
                .claim("roles", List.of("ESTUDIANTE"))
                .build();

        when(repositorio.buscarParaActualizar(25))
                .thenReturn(Optional.of(
                        solicitud(101, List.of(101L))));

        assertThatThrownBy(() ->
                controller.actualizarEstadoSolicitud(
                        tokenEstudiante,
                        25,
                        new SolicitudesController.CambioEstado(
                                "APROBADA", null)))
                .isInstanceOfSatisfying(
                        ErrorSolicitud.class,
                        error -> assertThat(error.estado)
                                .isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void rechazaEstadoDesconocido() {

        assertThatThrownBy(() ->
                controller.actualizarEstadoSolicitud(
                        token,
                        25,
                        new SolicitudesController.CambioEstado(
                                "ESTADO_INVALIDO", null)))
                .isInstanceOfSatisfying(
                        ErrorSolicitud.class,
                        error -> assertThat(error.estado)
                                .isEqualTo(HttpStatus.BAD_REQUEST));

        verifyNoInteractions(repositorio);
    }

    @Test
    void permiteAprobacionPorDocenteAsignado() {

        var tokenDocente = Jwt.withTokenValue("test")
                .header("alg", "HS256")
                .subject("docente.demo")
                .claim("roles", List.of("DOCENTE"))
                .build();

        var pendiente = solicitud(101, List.of(101L));

        var aprobada = new SolicitudesRepositorio.Solicitud(
                25, 101, 15, 701, 8,
                pendiente.tema(),
                pendiente.motivo(),
                List.of(101L),
                "APROBADA",
                pendiente.fechaCreacion(),
                "Solicitud revisada");

        when(repositorio.buscarParaActualizar(25))
                .thenReturn(Optional.of(pendiente));

        when(repositorio.actualizarEstado(
                25, "APROBADA", "Solicitud revisada"))
                .thenReturn(aprobada);

        var resultado = controller.actualizarEstadoSolicitud(
                tokenDocente,
                25,
                new SolicitudesController.CambioEstado(
                        "APROBADA", "Solicitud revisada"));

        assertThat(resultado.estado())
                .isEqualTo("APROBADA");
    }

    @Test
    void impideModificarSolicitudYaCancelada() {

        var tokenEstudiante = Jwt.withTokenValue("test")
                .header("alg", "HS256")
                .subject("estudiante.demo")
                .claim("roles", List.of("ESTUDIANTE"))
                .build();

        var cancelada = new SolicitudesRepositorio.Solicitud(
                25, 101, 15, 701, 8,
                "Algoritmos", "Repaso",
                List.of(101L),
                "CANCELADA",
                OffsetDateTime.now(),
                null);

        when(repositorio.buscarParaActualizar(25))
                .thenReturn(Optional.of(cancelada));

        assertThatThrownBy(() ->
                controller.actualizarEstadoSolicitud(
                        tokenEstudiante,
                        25,
                        new SolicitudesController.CambioEstado(
                                "CANCELADA", null)))
                .isInstanceOfSatisfying(
                        ErrorSolicitud.class,
                        error -> assertThat(error.estado)
                                .isEqualTo(HttpStatus.BAD_REQUEST));

        verify(repositorio, never())
                .actualizarEstado(anyLong(), any(), any());
    }
    
    @Test
    void listaSolicitudesAsignadasAlDocente() {

        var tokenDocente = Jwt.withTokenValue("test")
                .header("alg", "HS256")
                .subject("docente.demo")
                .claim("roles", List.of("DOCENTE"))
                .build();

        var pagina = new SolicitudesRepositorio.Pagina(
                List.of(solicitud(101, List.of(101L))),
                new SolicitudesRepositorio.Paginacion(
                        0, 20, 1, 1));

        when(repositorio.listar(8L, true, 0, 20, null))
                .thenReturn(pagina);

        var resultado = controller.listarSolicitudes(
                tokenDocente, 0, 20, null);

        assertThat(resultado.items()).hasSize(1);
        assertThat(resultado.items().getFirst().docenteId())
                .isEqualTo(8L);

        verify(repositorio).listar(
                8L, true, 0, 20, null);
    }

    @Test
    void deniegaListadoADocenteNoVinculado() {

        var tokenDocente = Jwt.withTokenValue("test")
                .header("alg", "HS256")
                .subject("docente.inexistente")
                .claim("roles", List.of("DOCENTE"))
                .build();

        assertThatThrownBy(() ->
                controller.listarSolicitudes(
                        tokenDocente, 0, 20, null))
                .isInstanceOfSatisfying(
                        ErrorSolicitud.class,
                        error -> assertThat(error.estado)
                                .isEqualTo(HttpStatus.FORBIDDEN));

        verifyNoInteractions(repositorio);
    }

    private void prepararAcademico(long estudiante) {

        var matricula = new ClienteAcademico.Matricula(
                estudiante, contexto, true);

        var docente = new ClienteAcademico.Asignacion(
                new ClienteAcademico.Persona(
                        601, "Docente", "Demo"),
                contexto,
                true);

        when(academico.periodoVigente(any()))
                .thenReturn(periodo);

        when(academico.contexto(
                eq(estudiante), eq(15L), eq(periodo), any()))
                .thenReturn(Optional.of(
                        new ClienteAcademico.Datos(
                                matricula, docente)));
    }

    private SolicitudesController.Entrada entrada(
            List<Long> participantes) {

        return new SolicitudesController.Entrada(
                15,
                701,
                8,
                "Algoritmos",
                "Necesito reforzar los conocimientos",
                participantes);
    }

    private SolicitudesRepositorio.Solicitud solicitud(
            long solicitante, List<Long> participantes) {

        return new SolicitudesRepositorio.Solicitud(
                25,
                solicitante,
                15,
                701,
                8,
                "Algoritmos",
                "Necesito reforzar los conocimientos",
                participantes,
                "PENDIENTE",
                OffsetDateTime.now(),
                null);
    }
}