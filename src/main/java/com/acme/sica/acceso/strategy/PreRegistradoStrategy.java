package com.acme.sica.acceso.strategy;

import com.acme.sica.acceso.ContextoIngreso;
import com.acme.sica.acceso.EscenarioIngreso;
import com.acme.sica.events.AuditActions;
import com.acme.sica.exception.BusinessException;
import com.acme.sica.model.EstadoVisita;
import com.acme.sica.model.Visita;
import com.acme.sica.repository.VisitaRepository;
import com.acme.sica.events.AuditLogger;
import com.acme.sica.util.Json;

/** Flujo 1 (y cierre de los flujos 2/3 ya aprobados): la visita aprobada pasa a 'Dentro' (check-in). */
public class PreRegistradoStrategy implements IngresoStrategy {

    private final VisitaRepository visitas;
    private final AuditLogger audit;

    public PreRegistradoStrategy(VisitaRepository visitas, AuditLogger audit) {
        this.visitas = visitas;
        this.audit = audit;
    }

    @Override
    public EscenarioIngreso escenario() {
        return EscenarioIngreso.PRE_REGISTRADO;
    }

    @Override
    public void ejecutar(ContextoIngreso ctx) {
        Visita aprobada = visitas.findAprobadaParaFecha(ctx.persona().id(), ctx.ahora().toLocalDate())
                .orElseThrow(() -> new BusinessException("No hay una visita aprobada para hoy."));
        aprobada.estado().pasarA(EstadoVisita.DENTRO);
        visitas.registrarEntrada(aprobada.id(), ctx.ahora());
        audit.registrar(AuditActions.CHECK_IN, "visitas", aprobada.id(),
                Json.obj().put("persona_id", ctx.persona().id()).put("persona", ctx.persona().nombre())
                        .put("documento", ctx.persona().documento())
                        .put("empresa_destino_id", aprobada.empresaDestinoId())
                        .put("escenario", escenario().name()));
        ctx.resultado(visitas.findById(aprobada.id()).orElseThrow(), escenario(), false);
    }
}
