package com.acme.sica.model;

import java.util.Arrays;

public enum TipoPersona implements DbValue {
    TRABAJADOR("Trabajador"),
    INVITADO("Invitado");

    private final String etiqueta;

    TipoPersona(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public static TipoPersona from(String valor) {
        return Arrays.stream(values())
                .filter(t -> t.etiqueta.equalsIgnoreCase(valor))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Tipo de persona desconocido: " + valor));
    }

    @Override
    public Object dbValue() {
        return etiqueta;
    }

    @Override
    public String toString() {
        return etiqueta;
    }
}
