package com.acme.sica.exception;

/**
 * Violación de una restricción de integridad (clave única o foránea). La lanza el adaptador de persistencia
 * para que el núcleo de negocio no tenga que conocer {@code java.sql}.
 */
public class ConstraintViolationException extends DataAccessException {
    public ConstraintViolationException(String message, Throwable cause) {
        super(message, cause);
    }
}
