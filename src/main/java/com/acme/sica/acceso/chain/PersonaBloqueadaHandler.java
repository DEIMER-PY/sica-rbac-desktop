package com.acme.sica.acceso.chain;

import com.acme.sica.acceso.ContextoIngreso;
import com.acme.sica.events.AuditActions;
import com.acme.sica.exception.BusinessException;
import com.acme.sica.events.AuditLogger;
import com.acme.sica.util.Json;

/** Eslabón 1: una persona con prohibición de ingreso es rechazada en TODOS los puntos de entrada. */
public class PersonaBloqueadaHandler extends IngresoHandler {

    private final AuditLogger audit;

    public PersonaBloqueadaHandler(AuditLogger audit) {
        this.audit = audit;
    }

    @Override
    protected void manejar(ContextoIngreso ctx) {
        if (ctx.persona().bloqueada()) {
            ctx.alRechazar(() -> audit.registrar(AuditActions.INGRESO_DENEGADO, "personas", ctx.persona().id(),
                    Json.obj().put("persona", ctx.persona().nombre()).put("documento", ctx.persona().documento()).put("motivo", "persona_con_prohibicion")));
            throw new BusinessException("ACCESO DENEGADO: " + ctx.persona().nombre()
                    + " tiene prohibición de ingreso. Notifique al supervisor de seguridad.");
        }
    }
}
