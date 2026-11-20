package com.acme.sica.view;

import org.junit.jupiter.api.Test;
import org.kordamp.ikonli.material2.Material2AL;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandPaletteTest {

    private final CommandPalette.Comando porteria =
            new CommandPalette.Comando("Portería", "Ir a Operación", Material2AL.HOME, "Ctrl+2", () -> { });

    @Test
    void busca_sin_tildes_ni_mayusculas() {
        assertEquals("porteria", CommandPalette.normalizar("  PORTERÍA "));
        assertTrue(porteria.coincide("porteria"));
        assertTrue(porteria.coincide("OPERACION"));
    }

    @Test
    void todas_las_palabras_deben_aparecer() {
        assertTrue(porteria.coincide("ir porte"));
        assertFalse(porteria.coincide("porteria reportes"));
    }

    @Test
    void consulta_vacia_muestra_todo() {
        assertTrue(porteria.coincide(""));
    }
}
