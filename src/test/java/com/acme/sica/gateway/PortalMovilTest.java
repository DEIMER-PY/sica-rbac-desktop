package com.acme.sica.gateway;

import com.acme.sica.acceso.EscenarioIngreso;
import com.acme.sica.acceso.FichaAcceso;
import com.acme.sica.acceso.ResultadoIngreso;
import com.acme.sica.acceso.SolicitudIngreso;
import com.acme.sica.exception.BusinessException;
import com.acme.sica.model.EstadoAcceso;
import com.acme.sica.model.EstadoVisita;
import com.acme.sica.model.Persona;
import com.acme.sica.model.TipoPersona;
import com.acme.sica.model.Visita;
import com.acme.sica.service.AccesoService;
import com.acme.sica.service.EmpresaService;
import com.acme.sica.service.PersonaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PortalMovilTest {

    private AccesoService acceso;
    private PersonaService personas;
    private PortalMovil portal;

    @BeforeEach
    void setUp() {
        acceso = mock(AccesoService.class);
        personas = mock(PersonaService.class);
        portal = new PortalMovil(acceso, personas, mock(EmpresaService.class));
    }

    private static Persona persona(int id, TipoPersona tipo) {
        return Persona.builder().id(id).nombre("Ana Ruiz").documento("123456").tipo(tipo)
                .estadoAcceso(EstadoAcceso.ACTIVO).build();
    }

    private static Visita visita(int id, EstadoVisita estado) {
        return Visita.builder().id(id).personaId(1).personaNombre("Ana Ruiz").empresaDestino(1, "NovaTech").estado(estado).build();
    }

    @Test
    void invitado_nuevo_se_crea_y_se_solicita_aprobacion() {
        when(acceso.consultarPorDocumento("123456")).thenReturn(Optional.empty());
        when(personas.crear(any())).thenReturn(persona(10, TipoPersona.INVITADO));
        when(acceso.registrarIngreso(any())).thenReturn(new ResultadoIngreso(visita(99, EstadoVisita.PENDIENTE),
                EscenarioIngreso.NO_ANUNCIADO, true, List.of()));

        PortalMovil.Seguimiento s = portal.solicitar("Ana Ruiz", " 123456 ", 1, "Entrevista");

        assertEquals(99, s.visitaId());
        assertTrue(s.nueva());
        ArgumentCaptor<SolicitudIngreso> cap = ArgumentCaptor.forClass(SolicitudIngreso.class);
        verify(acceso).registrarIngreso(cap.capture());
        assertTrue(cap.getValue().motivo().startsWith("[Portal móvil]"));
        assertFalse(cap.getValue().sinDocumento());
    }

    @Test
    void trabajador_no_puede_ingresar_desde_el_celular() {
        when(acceso.consultarPorDocumento("123456")).thenReturn(Optional.of(new FichaAcceso(
                persona(1, TipoPersona.TRABAJADOR), EscenarioIngreso.TRABAJADOR, Optional.empty(), Optional.empty(), Optional.empty())));

        BusinessException e = assertThrows(BusinessException.class, () -> portal.solicitar("Ana", "123456", 1, "x"));
        assertTrue(e.getMessage().contains("portería"));
        verify(acceso, never()).registrarIngreso(any());
    }

    @Test
    void solicitud_pendiente_existente_se_retoma_sin_duplicar() {
        when(acceso.consultarPorDocumento("123456")).thenReturn(Optional.of(new FichaAcceso(
                persona(1, TipoPersona.INVITADO), EscenarioIngreso.NO_ANUNCIADO, Optional.empty(),
                Optional.of(visita(7, EstadoVisita.PENDIENTE)), Optional.empty())));

        PortalMovil.Seguimiento s = portal.solicitar("Ana", "123456", 1, "x");

        assertEquals(7, s.visitaId());
        assertFalse(s.nueva());
        verify(acceso, never()).registrarIngreso(any());
    }

    @Test
    void exige_empresa_y_motivo() {
        assertThrows(BusinessException.class, () -> portal.solicitar("Ana", "123456", null, "x"));
        assertThrows(BusinessException.class, () -> portal.solicitar("Ana", "123456", 1, "  "));
    }
}
