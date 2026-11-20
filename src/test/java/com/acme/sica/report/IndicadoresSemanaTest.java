package com.acme.sica.report;

import com.acme.sica.model.EstadoVisita;
import com.acme.sica.model.Visita;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class IndicadoresSemanaTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 20);

    private static Visita v(int diasAtras, EstadoVisita estado, Integer aprobadaPor) {
        return Visita.builder().id(diasAtras).personaId(1).estado(estado).aprobadaPor(aprobadaPor, null)
                .fechaEntrada(HOY.minusDays(diasAtras).atTime(9, 0)).build();
    }

    @Test
    void arma_la_serie_diaria_y_compara_con_la_semana_anterior() {
        IndicadoresSemana i = IndicadoresSemana.de(List.of(
                v(0, EstadoVisita.DENTRO, null), v(0, EstadoVisita.FUERA, null), v(2, EstadoVisita.CERRADA_SISTEMA, null),
                v(8, EstadoVisita.FUERA, null), v(9, EstadoVisita.FUERA, null)), HOY);

        assertEquals(List.of(0L, 0L, 0L, 0L, 1L, 0L, 2L), i.visitasPorDia());
        assertEquals(1L, i.olvidadasPorDia().get(4));
        assertEquals(50.0, i.variacionVisitas(), 0.001);
    }

    @Test
    void la_tasa_de_aprobacion_solo_cuenta_solicitudes_resueltas() {
        IndicadoresSemana i = IndicadoresSemana.de(List.of(
                v(1, EstadoVisita.DENTRO, 4), v(1, EstadoVisita.FUERA, 4), v(1, EstadoVisita.FUERA, 5),
                v(1, EstadoVisita.RECHAZADO, 4), v(1, EstadoVisita.DENTRO, null)), HOY);

        assertEquals(0.75, i.tasaAprobacion(), 0.001);
        assertNull(IndicadoresSemana.de(List.of(), HOY).variacionVisitas());
        assertEquals(-1, IndicadoresSemana.de(List.of(), HOY).tasaAprobacion());
    }
}
