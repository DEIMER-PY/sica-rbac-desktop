package com.acme.sica.model;

import com.acme.sica.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EstadoVisitaTest {

    @Test
    void flujoFelizEsValido() {
        EstadoVisita e = EstadoVisita.PENDIENTE.pasarA(EstadoVisita.APROBADO)
                .pasarA(EstadoVisita.DENTRO)
                .pasarA(EstadoVisita.FUERA);
        assertEquals(EstadoVisita.FUERA, e);
        assertTrue(e.esFinal());
    }

    @Test
    void noSePuedeEntrarSinAprobacion() {
        assertThrows(BusinessException.class, () -> EstadoVisita.PENDIENTE.pasarA(EstadoVisita.DENTRO));
        assertThrows(BusinessException.class, () -> EstadoVisita.RECHAZADO.pasarA(EstadoVisita.DENTRO));
    }

    @Test
    void soloUnaVisitaDentroPuedeCerrarsePorSistema() {
        assertTrue(EstadoVisita.DENTRO.puedePasarA(EstadoVisita.CERRADA_SISTEMA));
        assertFalse(EstadoVisita.APROBADO.puedePasarA(EstadoVisita.CERRADA_SISTEMA));
    }

    @ParameterizedTest
    @EnumSource(EstadoVisita.class)
    void idsCoincidenConLaBaseDeDatos(EstadoVisita e) {
        assertEquals(e, EstadoVisita.fromId(e.id()));
    }
}
