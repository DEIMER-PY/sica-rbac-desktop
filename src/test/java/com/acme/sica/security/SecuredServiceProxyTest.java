package com.acme.sica.security;

import com.acme.sica.exception.AccessDeniedException;
import com.acme.sica.model.Usuario;
import com.acme.sica.repository.RolRepository;
import com.acme.sica.service.AuditLogger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SecuredServiceProxyTest {

    interface DemoService {
        @RequiresPermission("crear_persona")
        @Audited(accion = "CREACION_PERSONA", tabla = "personas")
        int crear(String nombre, String password);

        @RequiresPermission("crear_persona")
        @Audited(accion = "CREACION_PERSONA", tabla = "personas")
        int fallar(String nombre);

        String libre();
    }

    static class DemoServiceImpl implements DemoService {
        @Override
        public int crear(String nombre, String password) {
            return 42;
        }

        @Override
        public int fallar(String nombre) {
            throw new IllegalStateException("regla de negocio");
        }

        @Override
        public String libre() {
            return "ok";
        }
    }

    private final RolRepository roles = mock(RolRepository.class);
    private final AuditLogger audit = mock(AuditLogger.class);
    private final SessionContext session = SessionContext.get();
    private DemoService service;

    @BeforeEach
    void setUp() {
        session.open(new Usuario(7, "Guarda", "g@acme.com", "x", 3, "Guarda de Seguridad", true, null, null), Set.of());
        service = SecuredServiceProxy.wrap(DemoService.class, new DemoServiceImpl(), new AuthorizationGuard(roles, session), audit);
    }

    @AfterEach
    void tearDown() {
        session.close();
    }

    @Test
    void permiteYAuditaCuandoElRolTieneElPermiso() {
        when(roles.rolTienePermiso(3, "crear_persona")).thenReturn(true);

        assertEquals(42, service.crear("Ana", "secreta"));

        verify(audit).registrar(eq("CREACION_PERSONA"), eq("personas"), any(), contains("\"password\":\"***\""));
    }

    @Test
    void niegaConMensajeClaroYNoAuditaSinPermiso() {
        when(roles.rolTienePermiso(anyInt(), anyString())).thenReturn(false);

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () -> service.crear("Ana", "x"));

        assertEquals("crear_persona", ex.permiso());
        verify(audit, never()).registrar(any(), any(), any(), any());
    }

    @Test
    void noAuditaOperacionesFallidas() {
        when(roles.rolTienePermiso(3, "crear_persona")).thenReturn(true);

        assertThrows(IllegalStateException.class, () -> service.fallar("Ana"));

        verify(audit, never()).registrar(any(), any(), any(), any());
    }

    @Test
    void metodosSinAnotacionNoRequierenPermiso() {
        assertEquals("ok", service.libre());
        verify(roles, never()).rolTienePermiso(anyInt(), anyString());
    }
}
