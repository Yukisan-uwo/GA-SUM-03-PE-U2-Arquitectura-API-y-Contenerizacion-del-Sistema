
package com.sgra.gateway;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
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

    private record Cuenta(String passwordHash, String rol) {
    }

    private final JwtEncoder encoder;

    private final BCryptPasswordEncoder passwordEncoder =
            new BCryptPasswordEncoder();

    private final Map<String, Cuenta> cuentas = new HashMap<>();

    public AuthController(
            JwtEncoder encoder,
            @Value("${SGRA_DEMO_PASSWORD}") String password,
            @Value("${SGRA_AISLAMIENTO_PASSWORD:}") String aislamiento,
            @Value("${SGRA_DOCENTE_PASSWORD:}") String docente) {

        this.encoder = encoder;

        registrar("estudiante.demo", password, "ESTUDIANTE");
        registrar("estudiante.aislamiento.demo",
                aislamiento, "ESTUDIANTE");
        registrar("docente.demo", docente, "DOCENTE");
    }

    private void registrar(
            String usuario, String password, String rol) {

        if (password != null
                && !password.isBlank()
                && !password.startsWith("CAMBIAR_")) {

            cuentas.put(usuario, new Cuenta(
                    passwordEncoder.encode(password), rol));
        }
    }

    @PostMapping
    public ResponseEntity<?> iniciarSesion(
            @RequestBody Credenciales credenciales,
            HttpServletRequest request) {

        if (credenciales == null
                || credenciales.usuario() == null
                || credenciales.contrasena() == null
                || credenciales.usuario().isBlank()
                || credenciales.contrasena().isBlank()) {

            return problema(
                    HttpStatus.BAD_REQUEST,
                    "Los campos usuario y contrasena son obligatorios",
                    request);
        }

        var cuenta = cuentas.get(credenciales.usuario());

        if (cuenta == null
                || !passwordEncoder.matches(
                        credenciales.contrasena(),
                        cuenta.passwordHash())) {

            return problema(
                    HttpStatus.UNAUTHORIZED,
                    "Credenciales invalidas",
                    request);
        }

        Instant ahora = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(SecurityConfig.ISSUER)
                .subject(credenciales.usuario())
                .issuedAt(ahora)
                .expiresAt(ahora.plusSeconds(900))
                .claim("roles", List.of(cuenta.rol()))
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
            HttpMessageNotReadableException exception,
            HttpServletRequest request) {

        return problema(
                HttpStatus.BAD_REQUEST,
                "El cuerpo de la solicitud contiene JSON invalido",
                request);
    }

    private ResponseEntity<?> problema(
            HttpStatus estado,
            String mensaje,
            HttpServletRequest request) {

        return ResponseEntity.status(estado)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "timestamp", Instant.now().toString(),
                        "status", estado.value(),
                        "error", estado.getReasonPhrase(),
                        "message", mensaje,
                        "path", request.getRequestURI()));
    }

    public record Credenciales(
            String usuario,
            String contrasena) {
    }
}
