package com.safeops.api.exception;

// Se lanza cuando faltan datos o no son válidos en una petición (responde 400).
public class SolicitudInvalidaException extends RuntimeException {

    public SolicitudInvalidaException(String mensaje) {
        super(mensaje);
    }
}
