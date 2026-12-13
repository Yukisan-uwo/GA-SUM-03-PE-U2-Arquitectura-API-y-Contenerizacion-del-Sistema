package com.sgra.refuerzos;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TipoContenidoTests {

    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new SolicitudesController(
                    mock(ClienteAcademico.class),
                    mock(SolicitudesRepositorio.class),
                    mock(RegistroSolicitud.class)))
            .setControllerAdvice(new ManejoTipoContenido())
            .build();

    @Test
    void postRechazaTextoPlano() throws Exception {

        mvc.perform(post("/api/v1/solicitudes")
                .contentType(MediaType.TEXT_PLAIN)
                .content("texto"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415));
    }

    @Test
    void patchRechazaTextoPlano() throws Exception {

        mvc.perform(patch("/api/v1/solicitudes/1")
                .contentType(MediaType.TEXT_PLAIN)
                .content("texto"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415));
    }
}