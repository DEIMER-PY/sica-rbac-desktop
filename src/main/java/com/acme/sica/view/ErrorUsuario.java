package com.acme.sica.view;

import com.acme.sica.exception.AccessDeniedException;
import com.acme.sica.exception.BusinessException;
import com.acme.sica.exception.DataAccessException;

import java.sql.SQLException;
import java.util.HexFormat;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Traduce una excepción a un mensaje para personas: qué pasó, qué hacer y, aparte, el detalle técnico.
 * Los errores inesperados llevan un código de referencia que también queda en el registro de la aplicación,
 * para que soporte encuentre el caso exacto.
 *
 * @param titulo     qué pasó, en pocas palabras
 * @param mensaje    explicación comprensible
 * @param sugerencia qué puede hacer la persona ahora (puede ser nula)
 * @param tecnico    detalle técnico para soporte (puede ser nulo)
 * @param referencia código corto para errores inesperados (nulo en errores esperados)
 * @param grave      true si el error no es de validación (se registra en el log)
 */
public record ErrorUsuario(String titulo, String mensaje, String sugerencia, String tecnico, String referencia,
                           boolean grave) {

    public static ErrorUsuario de(Throwable t) {
        Throwable raiz = desenvolver(t);
        if (raiz instanceof AccessDeniedException e) {
            return new ErrorUsuario("Permiso insuficiente",
                    "Su rol no tiene el permiso «" + e.permiso() + "» que exige esta acción.",
                    "Si necesita hacerlo, pida a un administrador que le asigne el permiso en «Usuarios y roles».",
                    null, null, false);
        }
        if (raiz instanceof BusinessException e) {
            return new ErrorUsuario("No se pudo completar la acción", e.getMessage(), null, null, null, false);
        }
        if (raiz instanceof DataAccessException e) {
            return deBaseDeDatos(e);
        }
        String ref = nuevaReferencia();
        return new ErrorUsuario("Algo salió mal",
                "La acción no se completó por un error inesperado. Sus datos no se modificaron a medias.",
                "Intente de nuevo. Si vuelve a pasar, comparta el código " + ref + " con soporte.",
                tecnico(raiz), ref, true);
    }

    private static ErrorUsuario deBaseDeDatos(DataAccessException e) {
        SQLException sql = causaSql(e);
        String estado = sql == null || sql.getSQLState() == null ? "" : sql.getSQLState();
        int codigo = sql == null ? 0 : sql.getErrorCode();
        if (codigo == 1062) {
            return new ErrorUsuario("Ese dato ya está registrado",
                    "Ya existe un registro con el mismo valor " + campoDuplicado(sql.getMessage()) + ".",
                    "Busque el registro existente o corrija el dato repetido.", tecnico(sql), null, false);
        }
        if (codigo == 1451) {
            return new ErrorUsuario("No se puede eliminar",
                    "Este registro tiene información asociada (visitas, usuarios o incidentes) que debe conservarse.",
                    "En lugar de eliminarlo, puede desactivarlo o editarlo.", tecnico(sql), null, false);
        }
        if (codigo == 1452) {
            return new ErrorUsuario("Falta un dato relacionado",
                    "El registro hace referencia a algo que ya no existe (por ejemplo, una empresa eliminada).",
                    "Actualice la pantalla y vuelva a elegir la opción.", tecnico(sql), null, false);
        }
        if ("45000".equals(estado) && sql.getMessage() != null) {
            // mensajes de los triggers de la base de datos: ya están escritos para personas
            return new ErrorUsuario("Regla del sistema", sql.getMessage(), null, tecnico(sql), null, false);
        }
        if (estado.startsWith("08") || sql instanceof java.sql.SQLTransientConnectionException
                || sql instanceof java.sql.SQLNonTransientConnectionException) {
            return new ErrorUsuario("Sin conexión con la base de datos",
                    "SICA no pudo comunicarse con el servidor de base de datos.",
                    "Verifique que el servidor MySQL esté encendido y la red disponible; luego intente de nuevo.",
                    tecnico(sql), null, true);
        }
        String ref = nuevaReferencia();
        return new ErrorUsuario("Error al guardar o consultar",
                "La base de datos rechazó la operación.",
                "Intente de nuevo. Si vuelve a pasar, comparta el código " + ref + " con soporte.",
                tecnico(sql != null ? sql : e), ref, true);
    }

    /** "Duplicate entry '1001' for key 'personas.documento_identidad'" → «documento identidad». */
    static String campoDuplicado(String msg) {
        if (msg == null) {
            return "";
        }
        int k = msg.lastIndexOf("key '");
        if (k < 0) {
            return "";
        }
        String clave = msg.substring(k + 5).replace("'", "");
        clave = clave.substring(clave.lastIndexOf('.') + 1).replaceFirst("^(uk_|uq_|idx_)", "").replace('_', ' ');
        return "en «" + clave + "»";
    }

    private static Throwable desenvolver(Throwable t) {
        Throwable actual = t;
        while ((actual instanceof java.util.concurrent.CompletionException
                || actual instanceof java.util.concurrent.ExecutionException
                || actual instanceof java.lang.reflect.InvocationTargetException
                || actual instanceof java.lang.reflect.UndeclaredThrowableException) && actual.getCause() != null) {
            actual = actual.getCause();
        }
        return actual;
    }

    private static SQLException causaSql(Throwable t) {
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (c instanceof SQLException s) {
                return s;
            }
        }
        return null;
    }

    private static String tecnico(Throwable t) {
        StringBuilder sb = new StringBuilder();
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (!sb.isEmpty()) {
                sb.append("\nCausa: ");
            }
            sb.append(c.getClass().getSimpleName()).append(": ").append(c.getMessage());
            if (c instanceof SQLException s) {
                sb.append(" [SQLState ").append(s.getSQLState()).append(", código ").append(s.getErrorCode()).append(']');
            }
        }
        return sb.toString();
    }

    private static String nuevaReferencia() {
        byte[] b = new byte[2];
        ThreadLocalRandom.current().nextBytes(b);
        return "ERR-" + HexFormat.of().withUpperCase().formatHex(b);
    }
}
