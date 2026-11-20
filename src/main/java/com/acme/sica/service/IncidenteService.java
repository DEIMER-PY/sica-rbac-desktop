package com.acme.sica.service;

import com.acme.sica.events.AuditActions;
import com.acme.sica.model.Incidente;
import com.acme.sica.model.Permiso;
import com.acme.sica.security.Audited;
import com.acme.sica.security.RequiresPermission;

import java.util.List;

public interface IncidenteService {

    @RequiresPermission(Permiso.VER_INCIDENTES)
    List<Incidente> listar();

    /** Registra un incidente ocurrido durante una visita (el bloqueo de la persona es una acción aparte). */
    @RequiresPermission(Permiso.REGISTRAR_INCIDENTE)
    @Audited(accion = AuditActions.REGISTRO_INCIDENTE, tabla = "incidentes")
    Incidente registrar(Integer visitaId, String descripcion);
}
