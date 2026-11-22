package com.acme.sica.acceso.chain;

import com.acme.sica.acceso.ContextoIngreso;
import com.acme.sica.events.AuditActions;
import com.acme.sica.model.EstadoVisita;
import com.acme.sica.repository.VisitaRepository;
import com.acme.sica.events.AuditLogger;
import com.acme.sica.util.Json;

/**
 * Eslabón 2 (Flujo 4 - regularización): si la persona tiene una visita anterior en estado 'Dentro',
 * NO se bloquea el ingreso; la visita abierta se cierra como "Cerrada por Sistema (Salida Olvidada)"
 * y queda registrada en la bitácora para auditoría.
 */
public class SalidaOlvidadaHandler extends IngresoHandler {

    private final VisitaRepository visitas;
    private final AuditLogger audit;

    public SalidaOlvidadaHandler(VisitaRepository visitas, AuditLogger audit) {
        this.visitas = visitas;
        this.audit = audit;
    }

    @Override
    protected void manejar(ContextoIngreso ctx) {
        visitas.findAbiertaByPersona(ctx.persona().id()).ifPresent(abierta -> {
            EstadoVisita destino = abierta.estado().pasarA(EstadoVisita.CERRADA_SISTEMA);
            // fecha_salida queda NULL a propósito: la hora real de salida es desconocida.
            visitas.cambiarEstado(abierta.id(), destino, null);
            audit.registrar(AuditActions.CIERRE_SISTEMA_SALIDA_OLVIDADA, "visitas", abierta.id(),
                    Json.obj().put("persona_id", ctx.persona().id()).put("persona", ctx.persona().nombre())
                            .put("documento", ctx.persona().documento())
                            .put("fecha_entrada_anterior", abierta.fechaEntrada())
                            .put("detectado_en", ctx.ahora()));
            ctx.aviso("Se detectó una salida no registrada (visita #" + abierta.id()
                    + "). Se cerró automáticamente como 'Salida olvidada'.");
        });
    }
}
