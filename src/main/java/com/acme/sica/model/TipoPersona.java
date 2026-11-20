package com.acme.sica.model;

import java.util.Arrays;

public enum TipoPersona implements DbValue {
    TRABAJADOR(1, "Trabajador"),
    INVITADO(2, "Invitado");

    /** Id en el catálogo {@code tipos_persona} (coincide con data.sql). */
    private final int id;
    private final String etiqueta;

    TipoPersona(int id, String etiqueta) {
        this.id = id;
        this.etiqueta = etiqueta;
    }

    public int id() {
        return id;
    }

    public static TipoPersona from(String valor) {
        return Arrays.stream(values())
                .filter(t -> t.etiqueta.equalsIgnoreCase(valor))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Tipo de persona desconocido: " + valor));
    }

    @Override
    public Object dbValue() {
        return id;
    }

    @Override
    public String toString() {
        return etiqueta;
    }
}
