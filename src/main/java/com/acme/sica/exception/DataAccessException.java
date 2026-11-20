package com.acme.sica.exception;

/** Error técnico de acceso a datos (envuelve {@link java.sql.SQLException}). */
public class DataAccessException extends RuntimeException {
    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
