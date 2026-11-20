package com.acme.sica.service.impl;

import com.acme.sica.exception.BusinessException;
import com.acme.sica.model.EstadoAcceso;
import com.acme.sica.model.Persona;
import com.acme.sica.model.TipoPersona;
import com.acme.sica.repository.PersonaRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PersonaServiceImplTest {

    private final PersonaRepository repo = mock(PersonaRepository.class);
    private final PersonaServiceImpl service = new PersonaServiceImpl(repo);

    private static Persona.Builder base() {
        return Persona.builder().nombre("  Ana Ruiz ").documento("1234567").tipo(TipoPersona.INVITADO);
    }

    @Test
    void creaPersonaNormalizandoDatos() {
        when(repo.insert(any())).thenAnswer(inv -> ((Persona) inv.getArgument(0)).toBuilder().id(9).build());

        Persona p = service.crear(base().build());

        assertEquals(9, p.id());
        assertEquals("Ana Ruiz", p.nombre());
        assertEquals(EstadoAcceso.ACTIVO, p.estadoAcceso());
    }

    @Test
    void trabajadorSinEmpresaEsInvalido() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.crear(base().tipo(TipoPersona.TRABAJADOR).build()));
        assertEquals("Un trabajador debe pertenecer a una empresa.", ex.getMessage());
        verify(repo, never()).insert(any());
    }

    @Test
    void bloquearExigeMotivoYCambiaEstado() {
        when(repo.findById(1)).thenReturn(Optional.of(base().id(1).build()));

        assertThrows(BusinessException.class, () -> service.cambiarEstadoAcceso(1, EstadoAcceso.PROHIBIDO, " "));

        Persona bloqueada = service.cambiarEstadoAcceso(1, EstadoAcceso.PROHIBIDO, "Incidente grave");
        assertEquals(EstadoAcceso.PROHIBIDO, bloqueada.estadoAcceso());
        verify(repo).updateEstadoAcceso(1, EstadoAcceso.PROHIBIDO);
    }
}
