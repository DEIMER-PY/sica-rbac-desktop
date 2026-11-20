package com.acme.sica.exception;

/** Se lanza cuando el rol del usuario en sesión no posee el permiso requerido por una operación. */
public class AccessDeniedException extends RuntimeException {

    private final String permiso;

    public AccessDeniedException(String permiso) {
        super("Acceso denegado: su rol no tiene el permiso '" + permiso + "' requerido para esta operación.");
        this.permiso = permiso;
    }

    public String permiso() {
        return permiso;
    }
}
