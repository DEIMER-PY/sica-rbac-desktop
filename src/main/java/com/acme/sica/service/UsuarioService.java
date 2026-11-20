package com.acme.sica.service;

import com.acme.sica.events.AuditActions;
import com.acme.sica.model.Permiso;
import com.acme.sica.model.Rol;
import com.acme.sica.model.Usuario;
import com.acme.sica.security.Audited;
import com.acme.sica.security.RequiresPermission;

import java.util.List;
import java.util.Set;

public interface UsuarioService {

    @RequiresPermission(Permiso.VER_USUARIOS)
    List<Usuario> listar();

    @RequiresPermission(Permiso.VER_USUARIOS)
    List<Rol> roles();

    @RequiresPermission(Permiso.CREAR_USUARIO)
    @Audited(accion = AuditActions.CREACION_USUARIO, tabla = "usuarios")
    Usuario crear(Usuario usuario, String password);

    /** {@code nuevoPassword} vacío conserva la contraseña actual. */
    @RequiresPermission(Permiso.EDITAR_USUARIO)
    @Audited(accion = AuditActions.ACTUALIZACION_USUARIO, tabla = "usuarios")
    Usuario actualizar(Usuario usuario, String nuevoPassword);

    @RequiresPermission(Permiso.ELIMINAR_USUARIO)
    @Audited(accion = AuditActions.ELIMINACION_USUARIO, tabla = "usuarios")
    void eliminar(Integer id);

    @RequiresPermission(Permiso.GESTIONAR_ROLES)
    List<Permiso> permisos();

    @RequiresPermission(Permiso.GESTIONAR_ROLES)
    Set<String> permisosDeRol(Integer rolId);

    @RequiresPermission(Permiso.GESTIONAR_ROLES)
    @Audited(accion = AuditActions.ACTUALIZACION_PERMISOS_ROL, tabla = "rol_permisos")
    void asignarPermisos(Integer rolId, Set<Integer> permisoIds);
}
