package com.acme.sica.model;

/**
 * Permiso granular. Las constantes son solo los NOMBRES usados para pedir autorización;
 * qué rol posee cada permiso se define exclusivamente en la base de datos (tabla rol_permisos).
 */
public record Permiso(Integer id, String nombre, String descripcion) implements Identificable {

    public static final String VER_USUARIOS = "ver_usuarios";
    public static final String CREAR_USUARIO = "crear_usuario";
    public static final String EDITAR_USUARIO = "editar_usuario";
    public static final String ELIMINAR_USUARIO = "eliminar_usuario";
    public static final String GESTIONAR_ROLES = "gestionar_roles";
    public static final String VER_EMPRESAS = "ver_empresas";
    public static final String CREAR_EMPRESA = "crear_empresa";
    public static final String EDITAR_EMPRESA = "editar_empresa";
    public static final String ELIMINAR_EMPRESA = "eliminar_empresa";
    public static final String VER_PERSONAS = "ver_personas";
    public static final String CREAR_PERSONA = "crear_persona";
    public static final String EDITAR_PERSONA = "editar_persona";
    public static final String ELIMINAR_PERSONA = "eliminar_persona";
    public static final String BLOQUEAR_PERSONA = "bloquear_persona";
    public static final String VER_VISITAS = "ver_visitas";
    public static final String REGISTRAR_VISITA = "registrar_visita";
    public static final String PRE_REGISTRAR_VISITA = "pre_registrar_visita";
    public static final String APROBAR_VISITA = "aprobar_visita";
    public static final String REGISTRAR_SALIDA = "registrar_salida";
    public static final String REGISTRAR_INCIDENTE = "registrar_incidente";
    public static final String VER_INCIDENTES = "ver_incidentes";
    public static final String GENERAR_REPORTE = "generar_reporte";
    public static final String GENERAR_REPORTE_AUDITORIA = "generar_reporte_auditoria";
    public static final String MODO_EVACUACION = "modo_evacuacion";
}
