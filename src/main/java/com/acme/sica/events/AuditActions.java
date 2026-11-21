package com.acme.sica.events;

/** Catálogo de acciones registradas en {@code bitacora_auditoria.accion_realizada}. */
public final class AuditActions {

    private AuditActions() {
    }

    public static final String LOGIN_EXITOSO = "LOGIN_EXITOSO";
    public static final String LOGIN_FALLIDO = "LOGIN_FALLIDO";
    public static final String LOGOUT = "LOGOUT";

    public static final String CREACION_USUARIO = "CREACION_USUARIO";
    public static final String ACTUALIZACION_USUARIO = "ACTUALIZACION_USUARIO";
    public static final String ELIMINACION_USUARIO = "ELIMINACION_USUARIO";
    public static final String ACTUALIZACION_PERMISOS_ROL = "ACTUALIZACION_PERMISOS_ROL";

    public static final String CREACION_EMPRESA = "CREACION_EMPRESA";
    public static final String ACTUALIZACION_EMPRESA = "ACTUALIZACION_EMPRESA";
    public static final String ELIMINACION_EMPRESA = "ELIMINACION_EMPRESA";

    public static final String CREACION_PERSONA = "CREACION_PERSONA";
    public static final String ACTUALIZACION_PERSONA = "ACTUALIZACION_PERSONA";
    public static final String ELIMINACION_PERSONA = "ELIMINACION_PERSONA";
    public static final String CAMBIO_ESTADO_ACCESO = "CAMBIO_ESTADO_ACCESO";

    public static final String PRE_REGISTRO_VISITA = "PRE_REGISTRO_VISITA";
    public static final String SOLICITUD_INGRESO = "SOLICITUD_INGRESO";
    public static final String APROBACION_VISITA = "APROBACION_VISITA";
    public static final String RECHAZO_VISITA = "RECHAZO_VISITA";
    public static final String CHECK_IN = "CHECK_IN";
    public static final String CHECK_OUT = "CHECK_OUT";
    public static final String CIERRE_SISTEMA_SALIDA_OLVIDADA = "CIERRE_SISTEMA_SALIDA_OLVIDADA";
    public static final String INGRESO_DENEGADO = "INGRESO_DENEGADO";

    public static final String REGISTRO_INCIDENTE = "REGISTRO_INCIDENTE";
    public static final String EXPORTACION_REPORTE = "EXPORTACION_REPORTE";

    /** Alarma de evacuación (real o simulacro): todos los puestos la reciben por el sondeo de la bitácora. */
    public static final String EVACUACION_INICIADA = "EVACUACION_INICIADA";
    public static final String EVACUACION_FINALIZADA = "EVACUACION_FINALIZADA";

    /** Acciones que cambian el estado de visitas (refrescan pantallas de Guarda, Funcionario y Monitor). */
    public static final String[] VISITAS = {
            PRE_REGISTRO_VISITA, SOLICITUD_INGRESO, APROBACION_VISITA, RECHAZO_VISITA,
            CHECK_IN, CHECK_OUT, CIERRE_SISTEMA_SALIDA_OLVIDADA
    };
}
