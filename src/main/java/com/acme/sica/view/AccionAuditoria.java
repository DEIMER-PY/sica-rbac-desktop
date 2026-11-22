package com.acme.sica.view;

import com.acme.sica.events.AuditActions;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.feather.Feather;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Traduce los códigos de la bitácora (CHECK_IN, LOGIN_FALLIDO…) a lo que entiende una persona: texto, ícono y
 * categoría con color. También vuelve legibles los detalles JSON planos que guarda la capa de servicio.
 */
public record AccionAuditoria(String codigo, String texto, Ikon icono, Categoria categoria) {

    /** Grupos de la bitácora; la variante es la clase de color (success, warning, danger, accent, neutral). */
    public enum Categoria {
        ACCESOS("Accesos", "success"),
        ALERTAS("Alertas", "danger"),
        SESIONES("Sesiones", "neutral"),
        ADMINISTRACION("Administración", "warning"),
        EVACUACION("Evacuación", "danger"),
        REPORTES("Reportes", "accent");

        public final String nombre;
        public final String variante;

        Categoria(String nombre, String variante) {
            this.nombre = nombre;
            this.variante = variante;
        }
    }

    private static final Map<String, AccionAuditoria> CATALOGO = new LinkedHashMap<>();

    static {
        a(AuditActions.CHECK_IN, "Ingreso registrado", Feather.LOG_IN, Categoria.ACCESOS);
        a(AuditActions.CHECK_OUT, "Salida registrada", Feather.LOG_OUT, Categoria.ACCESOS);
        a(AuditActions.SOLICITUD_INGRESO, "Solicitud de ingreso", Feather.INBOX, Categoria.ACCESOS);
        a(AuditActions.PRE_REGISTRO_VISITA, "Invitado pre-registrado", Feather.CALENDAR, Categoria.ACCESOS);
        a(AuditActions.APROBACION_VISITA, "Ingreso aprobado", Feather.CHECK_CIRCLE, Categoria.ACCESOS);
        a(AuditActions.RECHAZO_VISITA, "Ingreso rechazado", Feather.X_CIRCLE, Categoria.ALERTAS);
        a(AuditActions.INGRESO_DENEGADO, "Ingreso denegado", Feather.SLASH, Categoria.ALERTAS);
        a(AuditActions.CIERRE_SISTEMA_SALIDA_OLVIDADA, "Salida olvidada cerrada", Feather.CLOCK, Categoria.ALERTAS);
        a(AuditActions.REGISTRO_INCIDENTE, "Incidente registrado", Feather.ALERT_TRIANGLE, Categoria.ALERTAS);
        a(AuditActions.LOGIN_FALLIDO, "Inicio de sesión fallido", Feather.LOCK, Categoria.ALERTAS);
        a(AuditActions.LOGIN_EXITOSO, "Inicio de sesión", Feather.UNLOCK, Categoria.SESIONES);
        a(AuditActions.LOGOUT, "Cierre de sesión", Feather.POWER, Categoria.SESIONES);
        a(AuditActions.CREACION_USUARIO, "Usuario creado", Feather.USER_PLUS, Categoria.ADMINISTRACION);
        a(AuditActions.ACTUALIZACION_USUARIO, "Usuario actualizado", Feather.USER_CHECK, Categoria.ADMINISTRACION);
        a(AuditActions.ELIMINACION_USUARIO, "Usuario eliminado", Feather.USER_X, Categoria.ADMINISTRACION);
        a(AuditActions.ACTUALIZACION_PERMISOS_ROL, "Permisos de rol cambiados", Feather.KEY, Categoria.ADMINISTRACION);
        a(AuditActions.CREACION_EMPRESA, "Empresa creada", Feather.BRIEFCASE, Categoria.ADMINISTRACION);
        a(AuditActions.ACTUALIZACION_EMPRESA, "Empresa actualizada", Feather.BRIEFCASE, Categoria.ADMINISTRACION);
        a(AuditActions.ELIMINACION_EMPRESA, "Empresa eliminada", Feather.TRASH_2, Categoria.ADMINISTRACION);
        a(AuditActions.CREACION_PERSONA, "Persona registrada", Feather.USER_PLUS, Categoria.ADMINISTRACION);
        a(AuditActions.ACTUALIZACION_PERSONA, "Persona actualizada", Feather.EDIT_2, Categoria.ADMINISTRACION);
        a(AuditActions.ELIMINACION_PERSONA, "Persona eliminada", Feather.TRASH_2, Categoria.ADMINISTRACION);
        a(AuditActions.CAMBIO_ESTADO_ACCESO, "Restricción de acceso cambiada", Feather.SHIELD, Categoria.ALERTAS);
        a(AuditActions.EVACUACION_INICIADA, "Evacuación iniciada", Feather.ALERT_OCTAGON, Categoria.EVACUACION);
        a(AuditActions.EVACUACION_FINALIZADA, "Evacuación finalizada", Feather.FLAG, Categoria.EVACUACION);
        a(AuditActions.EXPORTACION_REPORTE, "Reporte exportado", Feather.DOWNLOAD, Categoria.REPORTES);
    }

    private static void a(String codigo, String texto, Ikon icono, Categoria categoria) {
        CATALOGO.put(codigo, new AccionAuditoria(codigo, texto, icono, categoria));
    }

    /** Acción conocida o, si es nueva, una versión legible del código (EVACUACION_X → «Evacuacion x»). */
    public static AccionAuditoria de(String codigo) {
        if (codigo == null) {
            return new AccionAuditoria("", "Acción desconocida", Feather.HELP_CIRCLE, Categoria.REPORTES);
        }
        AccionAuditoria conocida = CATALOGO.get(codigo);
        if (conocida != null) {
            return conocida;
        }
        String t = codigo.replace('_', ' ').toLowerCase();
        Categoria c = codigo.startsWith("EVACUACION") ? Categoria.EVACUACION
                : codigo.contains("FALLID") || codigo.contains("DENEGAD") ? Categoria.ALERTAS : Categoria.REPORTES;
        return new AccionAuditoria(codigo, Character.toUpperCase(t.charAt(0)) + t.substring(1), Feather.ACTIVITY, c);
    }

    private static final Pattern PAR = Pattern.compile("\"([^\"]+)\"\\s*:\\s*(\"((?:[^\"\\\\]|\\\\.)*)\"|[^,}]+)");

    /**
     * Detalles JSON planos como pares legibles: {"persona_id":9,"documento":"10"} → {Persona id=9, Documento=10}.
     * Si el texto no es JSON, se devuelve tal cual bajo la clave «Detalle».
     */
    public static Map<String, String> detalles(String json) {
        Map<String, String> m = new LinkedHashMap<>();
        if (json == null || json.isBlank()) {
            return m;
        }
        String s = json.trim();
        if (!s.startsWith("{")) {
            m.put("Detalle", s);
            return m;
        }
        Matcher x = PAR.matcher(s);
        while (x.find()) {
            String valor = x.group(3) != null ? x.group(3).replace("\\\"", "\"") : x.group(2).trim();
            if (!"null".equals(valor)) {
                m.put(clave(x.group(1)), valor);
            }
        }
        if (m.isEmpty()) {
            m.put("Detalle", s);
        }
        return m;
    }

    /** Detalles en una línea: «Documento: 10 · Persona: Ana». */
    public static String resumen(String json) {
        Map<String, String> d = detalles(json);
        // en la línea corta, el nombre basta: el id queda en el panel de detalle
        boolean conNombre = d.containsKey("Persona");
        return String.join(" · ", d.entrySet().stream()
                .filter(e -> !(conNombre && e.getKey().equals("Persona id")))
                .map(e -> e.getKey() + ": " + e.getValue()).toList());
    }

    private static String clave(String k) {
        String t = k.replaceAll("([a-z])([A-Z])", "$1 $2").replace('_', ' ').toLowerCase();
        return Character.toUpperCase(t.charAt(0)) + t.substring(1);
    }
}
