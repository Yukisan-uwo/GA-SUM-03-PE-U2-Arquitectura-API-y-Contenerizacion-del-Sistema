package com.sgra.academico;

import java.util.Base64;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@Profile("poc")
class SeguridadAcademica {
    @Bean
    JwtDecoder jwtInterno(@Value("${SGRA_INTERNO_JWT_SECRET}") String secret) {
        byte[] key = Base64.getDecoder().decode(secret);
        if (key.length < 32) {
            throw new IllegalArgumentException("La clave JWT interna requiere al menos 32 bytes");
        }
        var decoder = NimbusJwtDecoder.withSecretKey(new SecretKeySpec(key, "HmacSHA256")).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer("sgra-e2-interno"));
        return decoder;
    }

    @Bean
    SecurityFilterChain seguridad(HttpSecurity http) throws Exception {
        return http.csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/api/asignaturas/*").permitAll()
                        .requestMatchers("/api/v1/interno/**").access((authentication, context) -> {
                            boolean permitido = authentication.get() instanceof JwtAuthenticationToken token
                                    && "MS01".equals(token.getToken().getSubject())
                                    && token.getToken().getAudience() != null
                                    && token.getToken().getAudience().contains("MS05")
                                    && token.getToken().getExpiresAt() != null;
                            return new AuthorizationDecision(permitido);
                        })
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> {
                })
                        .authenticationEntryPoint((request, response, error) -> {
                            response.setStatus(401);
                            response.setHeader("WWW-Authenticate", "Bearer");
                            response.setContentType("application/problem+json");
                            response.getWriter()
                                    .write("""
                                            {"type":"about:blank","title":"No autenticado","status":401,"codigo":"NO_AUTENTICADO"}
                                            """);
                        })
                        .accessDeniedHandler((request, response, error) -> {
                            response.setStatus(403);
                            response.setContentType("application/problem+json");
                            response.getWriter()
                                    .write("""
                                            {"type":"about:blank","title":"Acceso denegado","status":403,"codigo":"ACCESO_DENEGADO"}
                                            """);
                        }))
                .build();
    }
}
