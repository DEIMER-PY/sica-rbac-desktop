package com.acme.sica.repository;

import com.acme.sica.model.Permiso;
import com.acme.sica.model.Rol;

import java.util.List;
import java.util.Set;

public interface RolRepository {
    List<Rol> findAll();

    List<Permiso> findAllPermisos();

    Set<String> findNombresPermisosDeRol(int rolId);

    boolean rolTienePermiso(int rolId, String permiso);

    void reemplazarPermisos(int rolId, Set<Integer> permisoIds);
}
