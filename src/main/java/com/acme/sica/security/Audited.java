package com.acme.sica.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Marca una operación crítica: tras ejecutarse con éxito se inserta un registro en la bitácora. */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Audited {
    /** Acción registrada (ver {@link com.acme.sica.events.AuditActions}). */
    String accion();

    /** Tabla afectada. */
    String tabla();
}
