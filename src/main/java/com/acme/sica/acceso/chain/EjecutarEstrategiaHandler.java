package com.acme.sica.acceso.chain;

import com.acme.sica.acceso.ContextoIngreso;
import com.acme.sica.acceso.strategy.IngresoStrategy;
import com.acme.sica.acceso.strategy.IngresoStrategyResolver;

/** Último eslabón: selecciona la estrategia según el escenario y la ejecuta. */
public class EjecutarEstrategiaHandler extends IngresoHandler {

    private final IngresoStrategyResolver resolver;

    public EjecutarEstrategiaHandler(IngresoStrategyResolver resolver) {
        this.resolver = resolver;
    }

    @Override
    protected void manejar(ContextoIngreso ctx) {
        IngresoStrategy estrategia = resolver.resolver(ctx);
        estrategia.ejecutar(ctx);
    }
}
