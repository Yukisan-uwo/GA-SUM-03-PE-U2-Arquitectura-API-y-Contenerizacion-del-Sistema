package com.sgra.refuerzos;

import java.security.MessageDigest;
import java.util.Base64;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.time.Instant;
import java.util.Map;
import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

import tools.jackson.databind.ObjectMapper;

@Configuration
@Profile("poc")
class SeguridadRefuerzos {
    @Bean
    JwtDecoder jwtGateway(@Value("${SGRA_JWT_SECRET}") String secret) {
        var decoder = NimbusJwtDecoder.withSecretKey(clave(secret)).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer("sgra-e2"), new JwtClaimValidator<>("exp", exp -> exp != null)));
        return decoder;
    }

    @Bean
    JwtEncoder jwtInterno(@Value("${SGRA_INTERNO_JWT_SECRET}") String interno,
            @Value("${SGRA_JWT_SECRET}") String externo) {
        var key = clave(interno);
        if (MessageDigest.isEqual(key.getEncoded(), clave(externo).getEncoded())) {
            throw new IllegalArgumentException("Las claves JWT interna y externa deben ser distintas");
        }
        return NimbusJwtEncoder.withSecretKey(key)
                .algorithm(org.springframework.security.oauth2.jose.jws.MacAlgorithm.HS256).build();
    }

    private SecretKeySpec clave(String secret) {
        byte[] key = Base64.getDecoder().decode(secret);
        if (key.length < 32) {
            throw new IllegalArgumentException("La clave JWT requiere al menos 32 bytes");
        }
        return new SecretKeySpec(key, "HmacSHA256");
    }

    @Bean
    SecurityFilterChain seguridad(
            HttpSecurity http,
            ObjectMapper json) throws Exception {

        var roles = new JwtGrantedAuthoritiesConverter();

        roles.setAuthoritiesClaimName("roles");
        roles.setAuthorityPrefix("ROLE_");

        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(roles);

        AuthenticationEntryPoint noAutenticado =
                (request, response, exception) -> {

                    response.setHeader(
                            "WWW-Authenticate", "Bearer");

                    responderError(
                            json, request, response,
                            HttpStatus.UNAUTHORIZED,
                            "Token ausente o inválido");
                };

        AccessDeniedHandler accesoDenegado =
                (request, response, exception) ->
                        responderError(
                                json, request, response,
                                HttpStatus.FORBIDDEN,
                                "Permisos insuficientes");

        return http.csrf(csrf -> csrf.disable())

                .sessionManagement(session -> session
                        .sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS))

                .authorizeHttpRequests(auth -> auth

                        .requestMatchers(HttpMethod.GET,
                                "/actuator/health",
                                "/api/demo/asignaturas/*")
                        .permitAll()

                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/solicitudes")
                        .hasAnyRole("ESTUDIANTE", "DOCENTE")

                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/solicitudes",
                                "/api/v1/solicitudes/*")
                        .hasRole("ESTUDIANTE")

                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/solicitudes")
                        .hasRole("ESTUDIANTE")

                        .requestMatchers(HttpMethod.PATCH,
                                "/api/v1/solicitudes/*")
                        .hasAnyRole("ESTUDIANTE", "DOCENTE")

                        .anyRequest().denyAll())

                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(noAutenticado)
                        .accessDeniedHandler(accesoDenegado))

                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt
                                .jwtAuthenticationConverter(converter))
                        .authenticationEntryPoint(noAutenticado)
                        .accessDeniedHandler(accesoDenegado))

                .build();
    }
    private static void responderError(
            ObjectMapper json,
            HttpServletRequest request,
            HttpServletResponse response,
            HttpStatus estado,
            String mensaje) throws IOException {

        response.setStatus(estado.value());
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json");

        json.writeValue(response.getOutputStream(), Map.of(
                "timestamp", Instant.now().toString(),
                "status", estado.value(),
                "error", estado.getReasonPhrase(),
                "message", mensaje,
                "path", request.getRequestURI()));
    }
}
