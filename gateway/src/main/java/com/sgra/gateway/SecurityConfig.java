
package com.sgra.gateway;

import java.util.Base64;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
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
public class SecurityConfig {

    static final String ISSUER = "sgra-e2";

    @Bean
    SecretKey jwtKey(@Value("${SGRA_JWT_SECRET}") String secret) {
        byte[] key = Base64.getDecoder().decode(secret);

        if (key.length < 32) {
            throw new IllegalArgumentException(
                    "La clave JWT requiere al menos 32 bytes");
        }

        return new SecretKeySpec(key, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey key) {
        return NimbusJwtEncoder.withSecretKey(key)
                .algorithm(MacAlgorithm.HS256)
                .build();
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey key) {
        NimbusJwtDecoder decoder =
                NimbusJwtDecoder.withSecretKey(key)
                        .macAlgorithm(MacAlgorithm.HS256)
                        .build();

        decoder.setJwtValidator(
                JwtValidators.createDefaultWithIssuer(ISSUER));

        return decoder;
    }

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            ObjectMapper json,
            @Value("${SGRA_RATE_LIMIT_USUARIO:60}") int limiteUsuario) throws Exception {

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

        http.csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session
                        .sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth

                        .requestMatchers(HttpMethod.GET,
                                "/actuator/health")
                        .permitAll()

                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/sesiones")
                        .permitAll()

                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/solicitudes")
                        .hasAnyRole("ESTUDIANTE", "DOCENTE")

                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/demo/asignaturas/*",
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
                        .accessDeniedHandler(accesoDenegado));

        http.addFilterAfter(
                new RateLimitFilter(json, limiteUsuario),
                AnonymousAuthenticationFilter.class);

        return http.build();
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
