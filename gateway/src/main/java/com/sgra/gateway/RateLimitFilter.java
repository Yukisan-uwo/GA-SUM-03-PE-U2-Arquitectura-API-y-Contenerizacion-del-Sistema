
package com.sgra.gateway;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.time.Instant;
import tools.jackson.databind.ObjectMapper;

public class RateLimitFilter extends OncePerRequestFilter {

    private static final long VENTANA_SEGUNDOS = 60;
    private final Map<String, Ventana> solicitudes = new HashMap<>();
    private final ObjectMapper json;
    private final int limiteUsuario;
    
    public RateLimitFilter(ObjectMapper json) {
        this(json, 60);
    }

    public RateLimitFilter(ObjectMapper json, int limiteUsuario) {
        if (limiteUsuario < 1) {
            throw new IllegalArgumentException(
                    "El limite por usuario debe ser mayor que cero");
        }
        this.json = json;
        this.limiteUsuario = limiteUsuario;
    }

    private record Ventana(long vence, int cantidad) {}

    private synchronized long comprobar(String clave, int limite) {

        long ahora = System.currentTimeMillis() / 1000;

        solicitudes.entrySet().removeIf(
                entrada -> entrada.getValue().vence() <= ahora);

        Ventana actual = solicitudes.get(clave);

        if (actual == null) {
            solicitudes.put(clave,
                    new Ventana(ahora + VENTANA_SEGUNDOS, 1));
            return 0;
        }

        if (actual.cantidad() >= limite) {
            return Math.max(1, actual.vence() - ahora);
        }

        solicitudes.put(clave,
                new Ventana(actual.vence(), actual.cantidad() + 1));

        return 0;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain)
            throws ServletException, IOException {

        String ruta = request.getRequestURI();
        String metodo = request.getMethod();

        Authentication auth =
                SecurityContextHolder.getContext()
                        .getAuthentication();

        long espera = 0;

        boolean consulta =
                "GET".equals(metodo)
                && (ruta.startsWith("/api/v1/demo/asignaturas/")
                || ruta.equals("/api/v1/solicitudes")
                || ruta.startsWith("/api/v1/solicitudes/"));

        boolean registro =
                "POST".equals(metodo)
                && ruta.equals("/api/v1/solicitudes");

        if ("POST".equals(metodo)
                && "/api/v1/sesiones".equals(ruta)) {

            espera = comprobar(
                    "login:" + request.getRemoteAddr(), 5);

        }  else if ((consulta || registro || ("PATCH".equals(metodo) && ruta.startsWith("/api/v1/solicitudes/"))) && auth instanceof JwtAuthenticationToken && auth.isAuthenticated()) {

            espera = comprobar(
                    "usuario:" + auth.getName(), limiteUsuario);
        }

        if (espera > 0) {
                response.setStatus(429);
                response.setHeader("Retry-After", String.valueOf(espera));
                response.setContentType("application/json");
                response.setCharacterEncoding("UTF-8");

                json.writeValue(response.getOutputStream(), Map.of(
                        "timestamp", Instant.now().toString(),
                        "status", 429,
                        "error", "Too Many Requests",
                        "message", "Limite de solicitudes alcanzado",
                        "path", ruta));

                return;
        }

        chain.doFilter(request, response);
    }
}
