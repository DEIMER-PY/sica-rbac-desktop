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

    /** Listado de evacuación con el pase de lista: quién ya está a salvo y quién falta por confirmar. */
    @RequiresPermission(Permiso.MODO_EVACUACION)
    TablaReporte reporteEvacuacion(java.util.Collection<Integer> visitasASalvo);

    /**
     * Da la alarma de evacuación (o de simulacro). Queda en la bitácora y todos los puestos la reciben.
     *
     * @return personas dentro del complejo en el momento de la alarma
     */
    @RequiresPermission(Permiso.MODO_EVACUACION)
    @Audited(accion = AuditActions.EVACUACION_INICIADA, tabla = "visitas")
    int iniciarEvacuacion(boolean simulacro);

    /** Cierra la evacuación y deja en la bitácora el resultado del pase de lista y su duración. */
    @RequiresPermission(Permiso.MODO_EVACUACION)
    @Audited(accion = AuditActions.EVACUACION_FINALIZADA, tabla = "visitas")
    int finalizarEvacuacion(boolean simulacro, int personasASalvo, int personasSinConfirmar, long duracionSegundos);

    /** Evacuación en curso, si la hay (cualquier usuario la ve: es una alerta de seguridad, no un dato personal). */
    java.util.Optional<com.acme.sica.report.EvacuacionEnCurso> evacuacionEnCurso();

    @Audited(accion = AuditActions.EXPORTACION_REPORTE, tabla = "reportes")
    Path exportar(TablaReporte reporte, ReportExporter formato, Path destino);
}
