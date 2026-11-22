package com.acme.sica.view;

import com.acme.sica.model.Permiso;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.feather.Feather;

/** Catálogo de vistas: archivo FXML, título, ícono, sección del menú y permiso requerido para verla. */
public enum View {
    DASHBOARD("dashboard", "Inicio", Feather.GRID, "General", null),
    PORTERIA("porteria", "Portería", Feather.LOG_IN, "Operación", Permiso.REGISTRAR_VISITA),
    SOLICITUDES("solicitudes", "Solicitudes y pre-registro", Feather.USER_CHECK, "Operación", Permiso.APROBAR_VISITA),
    EVACUACION("evacuacion", "Modo evacuación", Feather.LIFE_BUOY, "Operación", Permiso.MODO_EVACUACION),
    PROYECCION("proyeccion", "Proyección en vivo", Feather.MONITOR, "Operación", Permiso.MODO_EVACUACION),
    VISITAS("visitas", "Historial de visitas", Feather.CLOCK, "Consultas", Permiso.VER_VISITAS),
    INCIDENTES("incidentes", "Incidentes", Feather.ALERT_TRIANGLE, "Consultas", Permiso.VER_INCIDENTES),
    REPORTES("reportes", "Reportes", Feather.BAR_CHART_2, "Consultas", Permiso.GENERAR_REPORTE),
    BITACORA("bitacora", "Bitácora de auditoría", Feather.SHIELD, "Consultas", Permiso.GENERAR_REPORTE_AUDITORIA),
    PERSONAS("personas", "Personas", Feather.USERS, "Administración", Permiso.VER_PERSONAS),
    EMPRESAS("empresas", "Empresas", Feather.BRIEFCASE, "Administración", Permiso.VER_EMPRESAS),
    USUARIOS("usuarios", "Usuarios y roles", Feather.KEY, "Administración", Permiso.VER_USUARIOS),
    AJUSTES("ajustes", "Ajustes", Feather.SETTINGS, "Preferencias", null);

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
