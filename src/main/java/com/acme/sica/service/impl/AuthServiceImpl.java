package com.acme.sica.service.impl;

import com.acme.sica.events.AuditActions;
import com.acme.sica.exception.BusinessException;
import com.acme.sica.model.Usuario;
import com.acme.sica.repository.RolRepository;
import com.acme.sica.repository.UsuarioRepository;
import com.acme.sica.security.PasswordHasher;
import com.acme.sica.security.SessionContext;
import com.acme.sica.events.AuditLogger;
import com.acme.sica.service.AuthService;
import com.acme.sica.util.Json;

import java.util.Optional;

public class AuthServiceImpl implements AuthService {

    static final String CREDENCIALES_INVALIDAS = "Correo o contraseña incorrectos.";

    private final UsuarioRepository usuarios;
    private final RolRepository roles;
    private final AuditLogger audit;
    private final SessionContext session;

    public AuthServiceImpl(UsuarioRepository usuarios, RolRepository roles, AuditLogger audit, SessionContext session) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.audit = audit;
        this.session = session;
    }

    @Override
    public Usuario login(String email, String password) {
        String correo = email == null ? "" : email.trim().toLowerCase();
        Optional<Usuario> candidato = usuarios.findByEmail(correo);

        if (candidato.isEmpty() || !PasswordHasher.matches(password, candidato.get().passwordHash())) {
            fallo(candidato.map(Usuario::id).orElse(null), correo, "credenciales_invalidas");
            throw new BusinessException(CREDENCIALES_INVALIDAS);
        }
        Usuario u = candidato.get();
        if (!u.activo()) {
            fallo(u.id(), correo, "usuario_inactivo");
            throw new BusinessException("El usuario está desactivado. Contacte al administrador.");
        }
        session.open(u, roles.findNombresPermisosDeRol(u.rolId()));
        audit.registrarComo(u.id(), AuditActions.LOGIN_EXITOSO, "usuarios", u.id(),
                Json.obj().put("email", correo).put("rol", u.rolNombre()));
        return u.sinPassword();
    }

    private void fallo(Integer usuarioId, String correo, String motivo) {
        audit.registrarComo(usuarioId, AuditActions.LOGIN_FALLIDO, "usuarios", usuarioId,
                Json.obj().put("email", correo).put("motivo", motivo));
    }

    @Override
    public void logout() {
        session.usuario().ifPresent(u ->
                audit.registrarComo(u.id(), AuditActions.LOGOUT, "usuarios", u.id(), null));
        session.close();
    }

    @Override
    public boolean baseDeDatosDisponible() {
        try {
            return !roles.findAll().isEmpty();
        } catch (com.acme.sica.exception.DataAccessException e) {
            return false;
        }
    }
}