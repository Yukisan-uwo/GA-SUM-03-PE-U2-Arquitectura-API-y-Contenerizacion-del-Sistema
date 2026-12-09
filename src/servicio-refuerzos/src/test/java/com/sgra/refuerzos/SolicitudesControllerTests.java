package com.sgra.refuerzos;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SolicitudesControllerTests {
    private final ClienteAcademico academico = mock(ClienteAcademico.class);
    private final SolicitudesRepositorio repositorio = mock(SolicitudesRepositorio.class);
    private final RegistroSolicitud registro = mock(RegistroSolicitud.class);
    private final SolicitudesController controller = new SolicitudesController(academico, repositorio, registro);
    private final Jwt token = Jwt.withTokenValue("test").header("alg", "HS256").subject("estudiante.demo").build();

    @Test
    void noConsultaElSgaNiRegistraSiElMotivoRecortadoEsInvalido() {
        assertThatThrownBy(() -> controller.crearSolicitudRefuerzo(token, entrada("  corto  "), null))
                .isInstanceOfSatisfying(ErrorSolicitud.class,
                        error -> assertThat(error.codigo).isEqualTo("MOTIVO_INVALIDO"));
        verifyNoInteractions(academico, registro);
    }

    @Test
    void noRegistraSiNoHayMatriculaVigente() {
        var periodo = new ClienteAcademico.Periodo(701, "Vigente", true);
        when(academico.periodoVigente(any())).thenReturn(periodo);
        when(academico.contexto(eq(501L), eq(15L), eq(periodo), any())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> controller.crearSolicitudRefuerzo(token, entrada("Repasar algoritmos"), null))
                .isInstanceOfSatisfying(ErrorSolicitud.class,
                        error -> assertThat(error.codigo).isEqualTo("MATRICULA_INVALIDA"));
        verifyNoInteractions(registro);
    }

    @Test
    void deniegaLecturaDirectaPorOtraCuenta() {
        when(repositorio.buscar(25)).thenReturn(Optional.of(new SolicitudesRepositorio.Solicitud(
                25, 102, 15, 8, "Repasar algoritmos", "INDIVIDUAL", "VIRTUAL", null, "PENDIENTE", null)));
        assertThatThrownBy(() -> controller.consultarSolicitudRefuerzo(token, 25))
                .isInstanceOfSatisfying(ErrorSolicitud.class,
                        error -> assertThat(error.estado).isEqualTo(HttpStatus.FORBIDDEN));
    }

    private SolicitudesController.Entrada entrada(String motivo) {
        var horario = new SolicitudesRepositorio.Horario(LocalDate.of(2026, 12, 10),
                LocalTime.of(14, 0), LocalTime.of(15, 0));
        return new SolicitudesController.Entrada(15, motivo, "INDIVIDUAL", null, horario, null);
    }
}
