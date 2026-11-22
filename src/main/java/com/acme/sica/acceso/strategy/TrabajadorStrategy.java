package com.acme.sica.acceso.strategy;

import com.acme.sica.acceso.ContextoIngreso;
import com.acme.sica.acceso.EscenarioIngreso;
import com.acme.sica.acceso.VisitaFactory;
import com.acme.sica.events.AuditActions;
import com.acme.sica.model.Visita;
import com.acme.sica.repository.VisitaRepository;
import com.acme.sica.events.AuditLogger;
import com.acme.sica.util.Json;

/** Trabajador que presenta su carnet: check-in directo. */
public class TrabajadorStrategy implements IngresoStrategy {

    private final VisitaRepository visitas;
    private final VisitaFactory factory;
    private final AuditLogger audit;

    public TrabajadorStrategy(VisitaRepository visitas, VisitaFactory factory, AuditLogger audit) {
        this.visitas = visitas;
        this.factory = factory;
        this.audit = audit;
    }

    @Override
    public EscenarioIngreso escenario() {
        return EscenarioIngreso.TRABAJADOR;
    }

    @Override
    public void ejecutar(ContextoIngreso ctx) {
        Visita v = visitas.insert(factory.ingresoDirecto(ctx.persona(), ctx.ahora(),
                ctx.solicitud().vehiculoPlaca(), ctx.operador().id()));
        audit.registrar(AuditActions.CHECK_IN, "visitas", v.id(),
                Json.obj().put("persona_id", ctx.persona().id()).put("persona", ctx.persona().nombre())
                        .put("documento", ctx.persona().documento())
                        .put("empresa_destino_id", v.empresaDestinoId())
                        .put("escenario", escenario().name()));
        ctx.resultado(v, escenario(), false);
    }
}
