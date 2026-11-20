package com.acme.sica.acceso.strategy;

import com.acme.sica.acceso.ContextoIngreso;
import com.acme.sica.acceso.EscenarioIngreso;
import com.acme.sica.acceso.VisitaFactory;
import com.acme.sica.events.AuditActions;
import com.acme.sica.exception.BusinessException;
import com.acme.sica.model.Visita;
import com.acme.sica.repository.VisitaRepository;
import com.acme.sica.service.AuditLogger;
import com.acme.sica.util.Json;

/**
 * Flujos 2 y 3: crea una solicitud pendiente y la publica (vía bitácora) para que el
 * Funcionario de la empresa destino la vea en tiempo real. Una instancia por escenario.
 */
public class SolicitudAprobacionStrategy implements IngresoStrategy {

    private final EscenarioIngreso escenario;
    private final VisitaRepository visitas;
    private final VisitaFactory factory;
    private final AuditLogger audit;

    private SolicitudAprobacionStrategy(EscenarioIngreso escenario, VisitaRepository visitas,
                                        VisitaFactory factory, AuditLogger audit) {
        this.escenario = escenario;
        this.visitas = visitas;
        this.factory = factory;
        this.audit = audit;
    }

    public static SolicitudAprobacionStrategy noAnunciado(VisitaRepository v, VisitaFactory f, AuditLogger a) {
        return new SolicitudAprobacionStrategy(EscenarioIngreso.NO_ANUNCIADO, v, f, a);
    }

    public static SolicitudAprobacionStrategy carnetOlvidado(VisitaRepository v, VisitaFactory f, AuditLogger a) {
        return new SolicitudAprobacionStrategy(EscenarioIngreso.CARNET_OLVIDADO, v, f, a);
    }

    @Override
    public EscenarioIngreso escenario() {
        return escenario;
    }

    @Override
    public void ejecutar(ContextoIngreso ctx) {
        Integer empresaDestino = escenario == EscenarioIngreso.CARNET_OLVIDADO
                ? ctx.persona().empresaId()
                : ctx.solicitud().empresaDestinoId();
        if (empresaDestino == null) {
            throw new BusinessException("Seleccione la empresa que el invitado va a visitar.");
        }
        String motivo = escenario == EscenarioIngreso.CARNET_OLVIDADO
                ? "Ingreso puntual: carnet olvidado"
                : ctx.solicitud().motivo();

        Visita v = visitas.insert(factory.solicitudPendiente(ctx.persona(), escenario, empresaDestino,
                ctx.solicitud().vehiculoPlaca(), motivo, ctx.operador() == null ? null : ctx.operador().id()));

        audit.registrar(AuditActions.SOLICITUD_INGRESO, "visitas", v.id(),
                Json.obj().put("persona_id", ctx.persona().id())
                        .put("persona", ctx.persona().nombre())
                        .put("documento", ctx.persona().documento())
                        .put("empresa_destino_id", empresaDestino)
                        .put("escenario", escenario.name())
                        .put("codigo", v.codigoPase()));
        ctx.aviso("Solicitud enviada a " + v.empresaDestinoNombre() + ". Esperando aprobación del funcionario…");
        ctx.resultado(v, escenario, true);
    }
}
