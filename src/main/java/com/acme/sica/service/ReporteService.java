package com.acme.sica.service;

import com.acme.sica.events.AuditActions;
import com.acme.sica.model.Permiso;
import com.acme.sica.report.ReportExporter;
import com.acme.sica.report.ResumenOperativo;
import com.acme.sica.report.TablaReporte;
import com.acme.sica.security.Audited;
import com.acme.sica.security.RequiresPermission;

import java.nio.file.Path;
import java.time.LocalDateTime;

public interface ReporteService {

    @RequiresPermission(Permiso.GENERAR_REPORTE)
    ResumenOperativo resumen(LocalDateTime desde, LocalDateTime hasta);

    @RequiresPermission(Permiso.GENERAR_REPORTE)
    TablaReporte reporteVisitas(LocalDateTime desde, LocalDateTime hasta);

    @RequiresPermission(Permiso.GENERAR_REPORTE)
    TablaReporte reporteIncidentes();

    @RequiresPermission(Permiso.GENERAR_REPORTE_AUDITORIA)
    TablaReporte reporteBitacora(LocalDateTime desde, LocalDateTime hasta);

    /** Listado de evacuación: quién está dentro del complejo en este instante. */
    @RequiresPermission(Permiso.MODO_EVACUACION)
    TablaReporte reporteEvacuacion();

    @Audited(accion = AuditActions.EXPORTACION_REPORTE, tabla = "reportes")
    Path exportar(TablaReporte reporte, ReportExporter formato, Path destino);
}
