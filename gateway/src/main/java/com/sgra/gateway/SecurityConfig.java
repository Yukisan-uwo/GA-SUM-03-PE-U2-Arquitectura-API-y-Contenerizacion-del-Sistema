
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
            HttpSecurity http) throws Exception {

        JwtGrantedAuthoritiesConverter roles =
                new JwtGrantedAuthoritiesConverter();

        roles.setAuthoritiesClaimName("roles");
        roles.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter =
                new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(roles);

        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session
                .sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET,
                    "/actuator/health").permitAll()
                .requestMatchers(HttpMethod.POST,
                    "/api/v1/sesiones").permitAll()
                .requestMatchers(HttpMethod.GET,
                    "/api/v1/demo/asignaturas/*",
                    "/api/v1/solicitudes",
                    "/api/v1/solicitudes/*")
                    .hasRole("ESTUDIANTE")
                .requestMatchers(HttpMethod.POST,
                    "/api/v1/solicitudes")
                    .hasRole("ESTUDIANTE")
                .anyRequest().denyAll())
            .oauth2ResourceServer(oauth -> oauth
                .jwt(jwt -> jwt
                    .jwtAuthenticationConverter(converter))
                .authenticationEntryPoint((request,
                    response, exception) -> {

                    response.setStatus(401);
                    response.setHeader(
                        "WWW-Authenticate", "Bearer");
                    response.setContentType(
                        "application/problem+json");

                    response.getWriter().write("""
                        {
                          "type":"about:blank",
                          "title":"No autenticado",
                          "status":401,
                          "detail":"Token ausente o invalido",
                          "codigo":"NO_AUTENTICADO"
                        }
                        """);
                })
                .accessDeniedHandler((request,
                    response, exception) -> {

                    response.setStatus(403);
                    response.setContentType(
                        "application/problem+json");

                    response.getWriter().write("""
                        {
                          "type":"about:blank",
                          "title":"Acceso denegado",
                          "status":403,
                          "detail":"Permisos insuficientes",
                          "codigo":"ACCESO_DENEGADO"
                        }
                        """);
                }));
        http.addFilterAfter(
            new RateLimitFilter(),
            AnonymousAuthenticationFilter.class);

        return http.build();
    }
}
