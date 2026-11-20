package com.acme.sica.view;

import com.acme.sica.model.Permiso;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.material2.Material2AL;
import org.kordamp.ikonli.material2.Material2MZ;

/** Catálogo de vistas: archivo FXML, título, ícono, sección del menú y permiso requerido para verla. */
public enum View {
    DASHBOARD("dashboard", "Inicio", Material2AL.DASHBOARD, "General", null),
    PORTERIA("porteria", "Portería", Material2MZ.SENSOR_DOOR, "Operación", Permiso.REGISTRAR_VISITA),
    SOLICITUDES("solicitudes", "Solicitudes y pre-registro", Material2AL.HOW_TO_REG, "Operación", Permiso.APROBAR_VISITA),
    EVACUACION("evacuacion", "Modo evacuación", Material2AL.DIRECTIONS_RUN, "Operación", Permiso.MODO_EVACUACION),
    PROYECCION("proyeccion", "Proyección en vivo", Material2MZ.TV, "Operación", Permiso.MODO_EVACUACION),
    VISITAS("visitas", "Historial de visitas", Material2AL.HISTORY, "Consultas", Permiso.VER_VISITAS),
    INCIDENTES("incidentes", "Incidentes", Material2MZ.REPORT_PROBLEM, "Consultas", Permiso.VER_INCIDENTES),
    REPORTES("reportes", "Reportes", Material2AL.INSERT_CHART, "Consultas", Permiso.GENERAR_REPORTE),
    BITACORA("bitacora", "Bitácora de auditoría", Material2MZ.SECURITY, "Consultas", Permiso.GENERAR_REPORTE_AUDITORIA),
    PERSONAS("personas", "Personas", Material2MZ.PEOPLE, "Administración", Permiso.VER_PERSONAS),
    EMPRESAS("empresas", "Empresas", Material2AL.BUSINESS, "Administración", Permiso.VER_EMPRESAS),
    USUARIOS("usuarios", "Usuarios y roles", Material2AL.ADMIN_PANEL_SETTINGS, "Administración", Permiso.VER_USUARIOS);

    private final String fxml;
    private final String titulo;
    private final Ikon icono;
    private final String seccion;
    private final String permiso;

    View(String fxml, String titulo, Ikon icono, String seccion, String permiso) {
        this.fxml = fxml;
        this.titulo = titulo;
        this.icono = icono;
        this.seccion = seccion;
        this.permiso = permiso;
    }

    public String fxmlPath() {
        return "/fxml/" + fxml + ".fxml";
    }

    public String titulo() {
        return titulo;
    }

    public Ikon icono() {
        return icono;
    }

    public String seccion() {
        return seccion;
    }

    /** Permiso necesario para mostrar la vista; {@code null} = visible para cualquier usuario autenticado. */
    public String permiso() {
        return permiso;
    }
}
