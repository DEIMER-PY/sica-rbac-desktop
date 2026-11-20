package com.acme.sica.service;

import com.acme.sica.events.AuditActions;
import com.acme.sica.model.EstadoAcceso;
import com.acme.sica.model.Permiso;
import com.acme.sica.model.Persona;
import com.acme.sica.security.Audited;
import com.acme.sica.security.RequiresPermission;

import java.util.List;
import java.util.Optional;

public interface PersonaService {

    @RequiresPermission(Permiso.VER_PERSONAS)
    List<Persona> listar();

    @RequiresPermission(Permiso.VER_PERSONAS)
    Optional<Persona> buscarPorDocumento(String documento);

    @RequiresPermission(Permiso.CREAR_PERSONA)
    @Audited(accion = AuditActions.CREACION_PERSONA, tabla = "personas")
    Persona crear(Persona persona);

    @RequiresPermission(Permiso.EDITAR_PERSONA)
    @Audited(accion = AuditActions.ACTUALIZACION_PERSONA, tabla = "personas")
    Persona actualizar(Persona persona);

    @RequiresPermission(Permiso.ELIMINAR_PERSONA)
    @Audited(accion = AuditActions.ELIMINACION_PERSONA, tabla = "personas")
    void eliminar(Integer id);

    /** Bloquea o desbloquea el acceso de una persona en todos los puntos de entrada. */
    @RequiresPermission(Permiso.BLOQUEAR_PERSONA)
    @Audited(accion = AuditActions.CAMBIO_ESTADO_ACCESO, tabla = "personas")
    Persona cambiarEstadoAcceso(Integer personaId, EstadoAcceso nuevoEstado, String motivo);
}
