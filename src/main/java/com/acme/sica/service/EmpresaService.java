package com.acme.sica.service;

import com.acme.sica.events.AuditActions;
import com.acme.sica.model.Empresa;
import com.acme.sica.model.Permiso;
import com.acme.sica.security.Audited;
import com.acme.sica.security.RequiresPermission;

import java.util.List;

public interface EmpresaService {

    @RequiresPermission(Permiso.VER_EMPRESAS)
    List<Empresa> listar();

    @RequiresPermission(Permiso.CREAR_EMPRESA)
    @Audited(accion = AuditActions.CREACION_EMPRESA, tabla = "empresas")
    Empresa crear(Empresa empresa);

    @RequiresPermission(Permiso.EDITAR_EMPRESA)
    @Audited(accion = AuditActions.ACTUALIZACION_EMPRESA, tabla = "empresas")
    Empresa actualizar(Empresa empresa);

    @RequiresPermission(Permiso.ELIMINAR_EMPRESA)
    @Audited(accion = AuditActions.ELIMINACION_EMPRESA, tabla = "empresas")
    void eliminar(Integer id);
}
