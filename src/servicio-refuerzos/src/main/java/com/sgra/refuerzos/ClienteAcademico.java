package com.sgra.refuerzos;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
@Profile("poc")
class ClienteAcademico {
    record Periodo(long id, String nombre, Boolean vigente) {
    }

    record Asignatura(long id, String nombre) {
    }

    record Persona(long id, String nombres, String apellidos) {
    }

    record Contexto(Asignatura asignatura, Periodo periodo, String curso, String paralelo) {
    }

    record Matricula(long estudianteId, Contexto contexto, Boolean vigente) {
    }

    record Asignacion(Persona docente, Contexto contexto, Boolean vigente) {
    }

    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    record Datos(Matricula matricula, Asignacion asignacionDocente) {
    }

    record Metadatos(String origen, Instant fechaObtencion) {
    }

    record Resultado(Datos datos, Metadatos metadatos) {
    }

    private final RestClient http;
    private final JwtEncoder encoder;

    ClienteAcademico(@Value("${sgra.academico.url}") String url, JwtEncoder encoder) {
        var cliente = java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build();
        var fabrica = new JdkClientHttpRequestFactory(cliente);
        fabrica.setReadTimeout(Duration.ofSeconds(2));
        this.http = RestClient.builder().baseUrl(url).requestFactory(fabrica).build();
        this.encoder = encoder;
    }

    Periodo periodoVigente(UUID correlacion) {
        List<Periodo> periodos = consultar("/api/v1/interno/periodos-academicos", correlacion,
                new ParameterizedTypeReference<List<Periodo>>() {
                }, false).orElseThrow();
        if (periodos.stream().anyMatch(p -> p == null || p.id() <= 0 || p.nombre() == null || p.vigente() == null)) {
            throw respuestaInvalida();
        }
        List<Periodo> vigentes = periodos.stream().filter(Periodo::vigente).toList();
        if (vigentes.size() != 1) {
            throw respuestaInvalida();
        }
        return vigentes.getFirst();
    }

    List<Matricula> matriculas(long estudiante, Periodo periodo, UUID correlacion) {
        var matriculas = consultar("/api/v1/interno/estudiantes/{id}/matriculas?periodoId={periodo}",
                correlacion, new ParameterizedTypeReference<List<Matricula>>() {
                }, false, estudiante, periodo.id()).orElseThrow();
        matriculas.forEach(item -> verificarMatricula(item, estudiante, periodo));
        return matriculas;
    }

    Optional<Datos> contexto(long estudiante, long asignatura, Periodo periodo, UUID correlacion) {
        return consultar(
                "/api/v1/interno/estudiantes/{id}/contexto-academico?asignaturaId={asignatura}&periodoId={periodo}",
                correlacion, new ParameterizedTypeReference<Resultado>() {
                }, true, estudiante, asignatura, periodo.id())
                .map(resultado -> {
                    var datos = resultado.datos();
                    var metadatos = resultado.metadatos();
                    if (datos == null || metadatos == null || !"SGA".equals(metadatos.origen())
                            || metadatos.fechaObtencion() == null) {
                        throw respuestaInvalida();
                    }
                    verificarMatricula(datos.matricula(), estudiante, periodo);
                    var contexto = datos.matricula().contexto();
                    if (contexto.asignatura().id() != asignatura) {
                        throw respuestaInvalida();
                    }
                    var docente = datos.asignacionDocente();
                    if (docente != null && (!contexto.equals(docente.contexto()) || docente.vigente() == null
                            || docente.docente() == null || docente.docente().id() <= 0
                            || docente.docente().nombres() == null || docente.docente().apellidos() == null)) {
                        throw respuestaInvalida();
                    }
                    return datos;
                });
    }

    private void verificarMatricula(Matricula matricula, long estudiante, Periodo periodo) {
        if (matricula == null || matricula.estudianteId() != estudiante || matricula.vigente() == null
                || matricula.contexto() == null) {
            throw respuestaInvalida();
        }
        var contexto = matricula.contexto();
        if (!periodo.equals(contexto.periodo()) || contexto.asignatura() == null
                || contexto.asignatura().id() <= 0 || contexto.asignatura().nombre() == null
                || contexto.curso() == null || contexto.paralelo() == null) {
            throw respuestaInvalida();
        }
    }

    private <T> Optional<T> consultar(String path, UUID correlacion, ParameterizedTypeReference<T> tipo,
            boolean admiteAusencia, Object... variables) {
        var ahora = Instant.now();
        var claims = JwtClaimsSet.builder().issuer("sgra-e2-interno").subject("MS01").audience(List.of("MS05"))
                .issuedAt(ahora).expiresAt(ahora.plusSeconds(30)).build();
        String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        try {
            T body = http.get().uri(path, variables).headers(headers -> headers.setBearerAuth(token))
                    .header("X-Correlacion-Id", correlacion.toString()).retrieve().body(tipo);
            if (body == null) {
                throw respuestaInvalida();
            }
            return Optional.of(body);
        } catch (HttpClientErrorException.NotFound e) {
            if (admiteAusencia && e.getResponseHeaders() != null
                    && e.getResponseHeaders().getContentType() != null
                    && org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON
                            .isCompatibleWith(e.getResponseHeaders().getContentType())) {
                throwIfUnexpectedNotFound(e);
                return Optional.empty();
            }
            throw respuestaInvalida();
        } catch (org.springframework.web.client.ResourceAccessException e) {
            throw new ErrorSolicitud(HttpStatus.SERVICE_UNAVAILABLE, "ACADEMICO_NO_DISPONIBLE",
                    "No se pudo contactar a Integración Académica");
        } catch (org.springframework.web.client.HttpServerErrorException.ServiceUnavailable e) {
            throw new ErrorSolicitud(HttpStatus.SERVICE_UNAVAILABLE, "ACADEMICO_NO_DISPONIBLE",
                    "Integración Académica no puede verificar los datos");
        } catch (RestClientException e) {
            throw respuestaInvalida();
        }
    }

    private void throwIfUnexpectedNotFound(HttpClientErrorException.NotFound error) {
        try {
            var problem = error.getResponseBodyAs(org.springframework.http.ProblemDetail.class);
            if (problem != null && problem.getStatus() == 404 && problem.getProperties() != null
                    && "CONTEXTO_NO_ENCONTRADO".equals(problem.getProperties().get("codigo"))) {
                return;
            }
        } catch (RestClientException | IllegalStateException e) {
            throw respuestaInvalida();
        }
        throw respuestaInvalida();
    }

    static ErrorSolicitud respuestaInvalida() {
        return new ErrorSolicitud(HttpStatus.SERVICE_UNAVAILABLE, "RESPUESTA_ACADEMICA_INVALIDA",
                "No se recibió una respuesta académica verificable");
    }
}
