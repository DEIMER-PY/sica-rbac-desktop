package com.acme.sica.events;

import java.util.Optional;
import java.util.Set;

/**
 * Traduce eventos de dominio a textos aptos para una pantalla pública (proyector, celular).
 * Privacidad por diseño: solo se muestra el primer nombre y la inicial del apellido, nunca documentos.
 */
public final class ActividadPublica {

    /** Acciones que tiene sentido mostrar en público; el resto (logins, CRUD, permisos) nunca se proyecta. */
    public static final Set<String> PUBLICABLES = Set.of(AuditActions.SOLICITUD_INGRESO, AuditActions.APROBACION_VISITA,
            AuditActions.RECHAZO_VISITA, AuditActions.CHECK_IN, AuditActions.CHECK_OUT, AuditActions.INGRESO_DENEGADO,
            AuditActions.PRE_REGISTRO_VISITA);

    private ActividadPublica() {
    }

    public static String anonimizar(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            return "Un visitante";
        }
        String[] p = nombre.trim().split("\\s+");
        return p.length == 1 ? p[0] : p[0] + " " + p[1].charAt(0) + ".";
    }

    public static Optional<String> describir(DomainEvent e) {
        if (!PUBLICABLES.contains(e.accion())) {
            return Optional.empty();
        }
        String quien = anonimizar(e.detalle("persona").orElse(null));
        return Optional.of(switch (e.accion()) {
            case AuditActions.SOLICITUD_INGRESO -> quien + " solicitó ingreso";
            case AuditActions.APROBACION_VISITA -> "Ingreso aprobado para " + quien;
            case AuditActions.RECHAZO_VISITA -> "Ingreso rechazado para " + quien;
            case AuditActions.CHECK_IN -> quien + " ingresó al complejo";
            case AuditActions.CHECK_OUT -> quien + " salió del complejo";
            case AuditActions.INGRESO_DENEGADO -> "Ingreso denegado en portería";
            default -> "Nuevo invitado pre-registrado";
        });
    }
}
