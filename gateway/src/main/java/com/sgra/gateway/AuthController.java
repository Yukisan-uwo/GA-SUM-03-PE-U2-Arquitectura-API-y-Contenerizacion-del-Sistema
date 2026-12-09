
package com.sgra.gateway;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/sesiones")
public class AuthController {

    private final JwtEncoder encoder;
    private final BCryptPasswordEncoder passwordEncoder =
            new BCryptPasswordEncoder();

    private final String passwordHash;

    public AuthController(
            JwtEncoder encoder,
            @Value("${SGRA_DEMO_PASSWORD}") String password) {

        this.encoder = encoder;
        this.passwordHash = passwordEncoder.encode(password);
    }

    @PostMapping
    public ResponseEntity<?> iniciarSesion(
            @RequestBody Credenciales credenciales) {

        if (credenciales == null
                || credenciales.usuario() == null
                || credenciales.contrasena() == null) {

            return solicitudInvalida(
                    "Los campos usuario y contrasena son obligatorios");
        }

        boolean passwordValida =
                passwordEncoder.matches(
                    credenciales.contrasena(), passwordHash);

        if (!"estudiante.demo".equals(credenciales.usuario())
                || !passwordValida) {

            return ResponseEntity.status(401)
                    .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .body(Map.of(
                        "type", "about:blank",
                        "title", "Credenciales invalidas",
                        "status", 401,
                        "detail", "No se pudo iniciar sesion",
                        "codigo", "CREDENCIALES_INVALIDAS"));
        }

        Instant ahora = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(SecurityConfig.ISSUER)
                .subject(credenciales.usuario())
                .issuedAt(ahora)
                .expiresAt(ahora.plusSeconds(900))
                .claim("roles", List.of("ESTUDIANTE"))
                .build();

        JwsHeader header =
                JwsHeader.with(MacAlgorithm.HS256).build();

        String token = encoder.encode(
                JwtEncoderParameters.from(header, claims))
                .getTokenValue();

        return ResponseEntity.ok()
                .header("Cache-Control", "no-store")
                .body(Map.of(
                    "accessToken", token,
                    "tokenType", "Bearer",
                    "expiresIn", 900));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<?> manejarJsonInvalido(
            HttpMessageNotReadableException exception) {

        return solicitudInvalida(
                "El cuerpo de la solicitud esta ausente o contiene JSON invalido");
    }

    private ResponseEntity<?> solicitudInvalida(String detalle) {

        return ResponseEntity.badRequest()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(Map.of(
                    "type", "about:blank",
                    "title", "Bad Request",
                    "status", 400,
                    "detail", detalle,
                    "codigo", "SOLICITUD_INVALIDA"));
    }

    public record Credenciales(
            String usuario,
            String contrasena) {
    }
}
