package com.acme.sica.security;

import com.acme.sica.exception.AccessDeniedException;
import com.acme.sica.model.Usuario;
import com.acme.sica.repository.RolRepository;

/**
 * Lógica de autorización RBAC: consulta en la base de datos si el rol del usuario en sesión
 * posee el permiso requerido. Si un administrador cambia la matriz rol-permisos, el cambio
 * aplica de inmediato sin reiniciar la aplicación.
 */
public class AuthorizationGuard {

    private final RolRepository rolRepository;
    private final SessionContext session;

    public AuthorizationGuard(RolRepository rolRepository, SessionContext session) {
        this.rolRepository = rolRepository;
        this.session = session;
    }

    public void check(String permiso) {
        Usuario u = session.usuario().orElseThrow(() -> new AccessDeniedException(permiso));
        if (u.rolId() == null || !rolRepository.rolTienePermiso(u.rolId(), permiso)) {
            throw new AccessDeniedException(permiso);
        }
    }
}
