package com.acme.sica.acceso.strategy;

import com.acme.sica.acceso.ContextoIngreso;
import com.acme.sica.acceso.EscenarioIngreso;
import com.acme.sica.model.TipoPersona;
import com.acme.sica.repository.VisitaRepository;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Determina el escenario de un ingreso y entrega la estrategia registrada para él. */
public class IngresoStrategyResolver {

    private final Map<EscenarioIngreso, IngresoStrategy> estrategias;
    private final VisitaRepository visitas;

    public IngresoStrategyResolver(List<IngresoStrategy> estrategias, VisitaRepository visitas) {
        this.estrategias = estrategias.stream().collect(Collectors.toMap(
                IngresoStrategy::escenario, Function.identity(), (a, b) -> b, () -> new EnumMap<>(EscenarioIngreso.class)));
        this.visitas = visitas;
    }

    public EscenarioIngreso detectar(ContextoIngreso ctx) {
        boolean tieneAprobada = visitas.findAprobadaParaFecha(ctx.persona().id(), ctx.ahora().toLocalDate()).isPresent();
        if (tieneAprobada) {
            return EscenarioIngreso.PRE_REGISTRADO;
        }
        if (ctx.persona().tipo() == TipoPersona.TRABAJADOR) {
            return ctx.solicitud().sinDocumento() ? EscenarioIngreso.CARNET_OLVIDADO : EscenarioIngreso.TRABAJADOR;
        }
        return EscenarioIngreso.NO_ANUNCIADO;
    }

    public IngresoStrategy resolver(ContextoIngreso ctx) {
        EscenarioIngreso escenario = detectar(ctx);
        IngresoStrategy s = estrategias.get(escenario);
        if (s == null) {
            throw new IllegalStateException("No hay estrategia registrada para " + escenario);
        }
        return s;
    }
}
