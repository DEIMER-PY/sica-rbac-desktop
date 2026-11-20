package com.acme.sica.service;

/**
 * Puerto de escritura en la bitácora (ISP: separado de la consulta, que sí exige permisos).
 * Lo usan el proxy de seguridad y los servicios cuando la acción depende del resultado.
 */
public interface AuditLogger {

    /** Registra a nombre del usuario en sesión. */
    void registrar(String accion, String tabla, Integer registroId, Object detalles);

    /** Registra a nombre de un usuario explícito (p. ej. login fallido, portal móvil). */
    void registrarComo(Integer usuarioId, String accion, String tabla, Integer registroId, Object detalles);
}
