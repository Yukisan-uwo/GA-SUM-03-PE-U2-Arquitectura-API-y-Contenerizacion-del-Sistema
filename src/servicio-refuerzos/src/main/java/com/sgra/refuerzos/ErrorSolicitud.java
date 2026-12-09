package com.sgra.refuerzos;

import org.springframework.http.HttpStatus;

class ErrorSolicitud extends RuntimeException {
    private static final long serialVersionUID = 1L;

    final HttpStatus estado;
    final String codigo;

    ErrorSolicitud(HttpStatus estado, String codigo, String detalle) {
        super(detalle);
        this.estado = estado;
        this.codigo = codigo;
    }

    static ErrorSolicitud regla(String codigo, String detalle) {
        return new ErrorSolicitud(HttpStatus.UNPROCESSABLE_ENTITY, codigo, detalle);
    }
}
