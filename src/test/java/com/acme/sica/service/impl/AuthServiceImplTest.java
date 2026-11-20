package com.acme.sica.service.impl;

import com.acme.sica.events.AuditActions;
import com.acme.sica.exception.BusinessException;
import com.acme.sica.model.Usuario;
import com.acme.sica.repository.RolRepository;
import com.acme.sica.repository.UsuarioRepository;
import com.acme.sica.security.PasswordHasher;
import com.acme.sica.security.SessionContext;
import com.acme.sica.service.AuditLogger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceImplTest {

    private static final String HASH = PasswordHasher.hash("Clave123*");

    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final RolRepository roles = mock(RolRepository.class);
    private final AuditLogger audit = mock(AuditLogger.class);
    private final SessionContext session = SessionContext.get();
    private final AuthServiceImpl auth = new AuthServiceImpl(usuarios, roles, audit, session);

    private static Usuario usuario(boolean activo) {
        return new Usuario(3, "Gabriel", "guarda@acme.com", HASH, 3, "Guarda de Seguridad", activo, null, null);
    }

    @AfterEach
    void tearDown() {
        session.close();
    }

    @Test
    void loginExitosoAbreSesionConPermisosYAudita() {
        when(usuarios.findByEmail("guarda@acme.com")).thenReturn(Optional.of(usuario(true)));
        when(roles.findNombresPermisosDeRol(3)).thenReturn(Set.of("registrar_visita"));

        Usuario u = auth.login("  Guarda@Acme.com ", "Clave123*");

        assertEquals(3, u.id());
        assertTrue(session.puede("registrar_visita"));
        verify(audit).registrarComo(eq(3), eq(AuditActions.LOGIN_EXITOSO), eq("usuarios"), eq(3), any());
    }

    @Test
    void passwordIncorrectoRegistraLoginFallido() {
        when(usuarios.findByEmail("guarda@acme.com")).thenReturn(Optional.of(usuario(true)));

        BusinessException ex = assertThrows(BusinessException.class, () -> auth.login("guarda@acme.com", "mala"));

        assertEquals(AuthServiceImpl.CREDENCIALES_INVALIDAS, ex.getMessage());
        assertTrue(session.session().isEmpty());
        verify(audit).registrarComo(eq(3), eq(AuditActions.LOGIN_FALLIDO), eq("usuarios"), eq(3), any());
    }

    @Test
    void usuarioInexistenteRegistraFalloSinUsuario() {
        when(usuarios.findByEmail(any())).thenReturn(Optional.empty());

        assertThrows(BusinessException.class, () -> auth.login("nadie@acme.com", "x"));

        verify(audit).registrarComo(eq(null), eq(AuditActions.LOGIN_FALLIDO), eq("usuarios"), eq(null), any());
    }

    @Test
    void usuarioInactivoNoPuedeIngresar() {
        when(usuarios.findByEmail("guarda@acme.com")).thenReturn(Optional.of(usuario(false)));

        assertThrows(BusinessException.class, () -> auth.login("guarda@acme.com", "Clave123*"));
        assertTrue(session.session().isEmpty());
    }
}
