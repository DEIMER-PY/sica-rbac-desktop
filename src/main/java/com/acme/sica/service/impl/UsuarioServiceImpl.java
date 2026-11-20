package com.acme.sica.service.impl;

import com.acme.sica.exception.BusinessException;
import com.acme.sica.model.Permiso;
import com.acme.sica.model.Rol;
import com.acme.sica.model.Usuario;
import com.acme.sica.repository.RolRepository;
import com.acme.sica.repository.UsuarioRepository;
import com.acme.sica.security.PasswordHasher;
import com.acme.sica.security.SessionContext;
import com.acme.sica.service.UsuarioService;

import java.util.List;
import java.util.Objects;
import java.util.Set;

public class UsuarioServiceImpl implements UsuarioService {

    private final UsuarioRepository usuarios;
    private final RolRepository roles;
    private final SessionContext session;

    public UsuarioServiceImpl(UsuarioRepository usuarios, RolRepository roles, SessionContext session) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.session = session;
    }

    @Override
    public List<Usuario> listar() {
        return usuarios.findAll().stream().map(Usuario::sinPassword).toList();
    }

    @Override
    public List<Rol> roles() {
        return roles.findAll();
    }

    @Override
    public Usuario crear(Usuario usuario, String password) {
        Usuario u = validar(usuario);
        Validaciones.password(password);
        Usuario creado = Validaciones.unico(() -> usuarios.insert(u.conPasswordHash(PasswordHasher.hash(password))),
                "Ya existe un usuario con el correo " + u.email() + ".");
        return creado.sinPassword();
    }

    @Override
    public Usuario actualizar(Usuario usuario, String nuevoPassword) {
        Usuario u = validar(usuario);
        if (Objects.equals(u.id(), session.usuarioIdOrNull()) && !u.activo()) {
            throw new BusinessException("No puede desactivar su propio usuario.");
        }
        Validaciones.unico(() -> {
            usuarios.update(u);
            return u;
        }, "Ya existe otro usuario con el correo " + u.email() + ".");
        if (nuevoPassword != null && !nuevoPassword.isBlank()) {
            Validaciones.password(nuevoPassword);
            usuarios.updatePassword(u.id(), PasswordHasher.hash(nuevoPassword));
        }
        return u.sinPassword();
    }

    @Override
    public void eliminar(Integer id) {
        if (Objects.equals(id, session.usuarioIdOrNull())) {
            throw new BusinessException("No puede eliminar su propio usuario.");
        }
        Validaciones.borrar(() -> usuarios.delete(id), "el usuario (desactívelo en su lugar)");
    }

    @Override
    public List<Permiso> permisos() {
        return roles.findAllPermisos();
    }

    @Override
    public Set<String> permisosDeRol(Integer rolId) {
        return roles.findNombresPermisosDeRol(rolId);
    }

    @Override
    public void asignarPermisos(Integer rolId, Set<Integer> permisoIds) {
        roles.reemplazarPermisos(rolId, permisoIds);
    }

    private Usuario validar(Usuario u) {
        if (u.rolId() == null) {
            throw new BusinessException("Seleccione un rol.");
        }
        String rolNombre = roles.findAll().stream()
                .filter(r -> r.id().equals(u.rolId()))
                .map(Rol::nombre)
                .findFirst()
                .orElseThrow(() -> new BusinessException("El rol seleccionado no existe."));
        if (Rol.FUNCIONARIO.equals(rolNombre) && u.empresaId() == null) {
            throw new BusinessException("Un Funcionario de Empresa debe estar asociado a una empresa.");
        }
        return new Usuario(u.id(), Validaciones.texto(u.nombre(), "nombre", 100), Validaciones.email(u.email()),
                u.passwordHash(), u.rolId(), rolNombre, u.activo(), u.empresaId(), u.empresaNombre());
    }
}
