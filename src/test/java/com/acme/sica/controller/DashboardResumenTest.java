package com.acme.sica.controller;

import com.acme.sica.report.ResumenOperativo;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DashboardResumenTest {

    private static ResumenOperativo resumen(long dentro, long pendientes, long olvidadas, long incidentes) {
        return new ResumenOperativo(6, dentro, pendientes, olvidadas, incidentes, 0, Map.of(), Map.of(), Map.of());
    }

    @Test
    void usa_singular_y_plural_correctos() {
        assertEquals("Hay 1 persona dentro del complejo y 1 solicitud espera respuesta. "
                        + "En los últimos 7 días: 1 salida olvidada y 2 incidentes.",
                DashboardController.fraseResumen(resumen(1, 1, 1, 2)));
    }

    @Test
    void sin_alertas_lo_dice_de_forma_explicita() {
        assertEquals("Hay 2 personas dentro del complejo y ninguna solicitud espera respuesta. "
                        + "Sin salidas olvidadas ni incidentes en los últimos 7 días.",
                DashboardController.fraseResumen(resumen(2, 0, 0, 0)));
    }
}
