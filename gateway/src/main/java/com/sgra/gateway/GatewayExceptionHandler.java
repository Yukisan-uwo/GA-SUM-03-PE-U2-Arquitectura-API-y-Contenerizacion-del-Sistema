package com.sgra.gateway;

import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.net.http.HttpTimeoutException;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import java.util.Map;

@RestControllerAdvice
public class GatewayExceptionHandler {

    @ExceptionHandler(ResourceAccessException.class)
    public ResponseEntity<Map<String, Object>> accesoFallido(
            ResourceAccessException excepcion) {

        Throwable causa = excepcion;

        while (causa != null) {

            if (causa instanceof SocketTimeoutException
                    || causa instanceof HttpTimeoutException) {

                return problema(
                        HttpStatus.GATEWAY_TIMEOUT,
                        "TIMEOUT_GATEWAY",
                        "Se agoto el tiempo de espera del servicio");
            }

            if (causa instanceof ConnectException
                    || causa instanceof UnknownHostException
                    || causa instanceof NoRouteToHostException) {

                return problema(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "SERVICIO_NO_DISPONIBLE",
                        "El servicio solicitado no esta disponible");
            }

            causa = causa.getCause();
        }

        return problema(
                HttpStatus.BAD_GATEWAY,
                "RESPUESTA_DEPENDENCIA_INVALIDA",
                "No se pudo completar la comunicacion");
    }

    @ExceptionHandler(RestClientException.class)
    public ResponseEntity<Map<String, Object>> respuestaInvalida(
            RestClientException excepcion) {

        return problema(
                HttpStatus.BAD_GATEWAY,
                "RESPUESTA_DEPENDENCIA_INVALIDA",
                "Error en la comunicacion con el servicio");
    }

    private ResponseEntity<Map<String, Object>> problema(
        HttpStatus estado,
        String codigo,
        String detalle) {

    return ResponseEntity.status(estado)
            .contentType(MediaType.APPLICATION_PROBLEM_JSON)
            .body(Map.of(
                "type", "about:blank",
                "title", estado.getReasonPhrase(),
                "status", estado.value(),
                "detail", detalle,
                "codigo", codigo
            ));
    }
}
