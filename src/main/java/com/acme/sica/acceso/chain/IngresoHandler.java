package com.acme.sica.acceso.chain;

import com.acme.sica.acceso.ContextoIngreso;

/**
 * Patrón Chain of Responsibility: cada eslabón valida o prepara un aspecto del ingreso y decide
 * si detiene el proceso (lanzando una excepción) o lo pasa al siguiente eslabón.
 */
public abstract class IngresoHandler {

    private IngresoHandler siguiente;

    /** Enlaza el siguiente eslabón y lo devuelve para encadenar con fluidez. */
    public IngresoHandler enlazar(IngresoHandler siguiente) {
        this.siguiente = siguiente;
        return siguiente;
    }

    public final void procesar(ContextoIngreso ctx) {
        manejar(ctx);
        if (siguiente != null) {
            siguiente.procesar(ctx);
        }
    }

    protected abstract void manejar(ContextoIngreso ctx);
}
