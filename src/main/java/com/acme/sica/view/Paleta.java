package com.acme.sica.view;

import java.util.List;

/**
 * Colores de identidad de cada edificio, en el mismo orden que el plano (A, B, C…).
 * Los usan la ocupación de Inicio y las barras de Reportes para que un edificio se reconozca en toda la app.
 */
public final class Paleta {

    public static final List<String> EDIFICIOS =
            List.of("#5ee0a0", "#8fb0ff", "#f5b301", "#fb8b84", "#c4a5ff", "#5cd4e6");

    private Paleta() {
    }

    public static String edificio(int indice) {
        return EDIFICIOS.get(Math.floorMod(indice, EDIFICIOS.size()));
    }
}
