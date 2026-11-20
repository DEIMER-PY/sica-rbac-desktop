package com.acme.sica.exception;

/** Violación de una regla de negocio; su mensaje se muestra al usuario tal cual. */
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}
