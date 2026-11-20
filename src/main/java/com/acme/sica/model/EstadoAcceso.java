package com.acme.sica.model;

import java.util.Arrays;

/** Estados de {@code persona_estados_acceso}; el id coincide con data.sql. */
public enum EstadoAcceso implements DbValue {
    ACTIVO(1, "Activo"),
    PROHIBIDO(2, "Con Prohibicion de Ingreso");

    private final int id;
    private final String nombre;

    EstadoAcceso(int id, String nombre) {
        this.id = id;
        this.nombre = nombre;
    }

    public static EstadoAcceso fromId(int id) {
        return Arrays.stream(values()).filter(e -> e.id == id).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Estado de acceso desconocido: " + id));
    }

    public int id() {
        return id;
    }

    @Override
    public Object dbValue() {
        return id;
    }

    @Override
    public String toString() {
        return this == PROHIBIDO ? "Con prohibición de ingreso" : nombre;
    }
}
