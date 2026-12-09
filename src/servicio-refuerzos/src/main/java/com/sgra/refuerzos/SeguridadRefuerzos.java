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
    SecurityFilterChain seguridad(HttpSecurity http) throws Exception {
        var roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName("roles");
        roles.setAuthorityPrefix("ROLE_");
        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(roles);

        return http.csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/actuator/health", "/api/demo/asignaturas/*").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/solicitudes", "/api/v1/solicitudes/*")
                        .hasRole("ESTUDIANTE")
                        .requestMatchers(HttpMethod.POST, "/api/v1/solicitudes").hasRole("ESTUDIANTE")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(converter))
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
