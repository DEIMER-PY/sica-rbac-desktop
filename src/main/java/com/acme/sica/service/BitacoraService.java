package com.acme.sica.service;

import com.acme.sica.model.Permiso;
import com.acme.sica.model.RegistroAuditoria;
import com.acme.sica.security.RequiresPermission;

import java.time.LocalDateTime;
import java.util.List;

/** Consulta de la bitácora (solo lectura; la escritura la hace {@link AuditLogger}). */
public interface BitacoraService {

    @RequiresPermission(Permiso.GENERAR_REPORTE_AUDITORIA)
    List<RegistroAuditoria> consultar(LocalDateTime desde, LocalDateTime hasta);
}
