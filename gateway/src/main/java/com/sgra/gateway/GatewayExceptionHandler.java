package com.sgra.gateway;

import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.net.http.HttpTimeoutException;
import java.time.Instant;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;

@RestControllerAdvice
public class GatewayExceptionHandler {

    @ExceptionHandler(ResourceAccessException.class)
    public ResponseEntity<Map<String, Object>> accesoFallido(
            ResourceAccessException excepcion,
            HttpServletRequest request) {

        Throwable causa = excepcion;

        while (causa != null) {

            if (causa instanceof SocketTimeoutException
                    || causa instanceof HttpTimeoutException) {

                return problema(
                        HttpStatus.GATEWAY_TIMEOUT,
                        "Se agoto el tiempo de espera del servicio",
                        request);
            }

            if (causa instanceof ConnectException
                    || causa instanceof UnknownHostException
                    || causa instanceof NoRouteToHostException) {

                return problema(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "El servicio solicitado no esta disponible",
                        request);
            }

            causa = causa.getCause();
        }

        return problema(
                HttpStatus.BAD_GATEWAY,
                "No se pudo completar la comunicacion",
                request);
    }

    @ExceptionHandler(RestClientException.class)
    public ResponseEntity<Map<String, Object>> respuestaInvalida(
            RestClientException excepcion,
            HttpServletRequest request) {

        return problema(
                HttpStatus.BAD_GATEWAY,
                "Error en la comunicacion con el servicio",
                request);
    }

    private ResponseEntity<Map<String, Object>> problema(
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
}
