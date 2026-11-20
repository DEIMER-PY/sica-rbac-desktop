package com.acme.sica.acceso;

/** Escenarios de ingreso descritos en el enunciado. */
public enum EscenarioIngreso {
    /** Flujo 1: invitado con visita aprobada para hoy. */
    PRE_REGISTRADO("Invitado pre-registrado"),
    /** Trabajador que presenta su carnet: ingreso directo. */
    TRABAJADOR("Trabajador con carnet"),
    /** Flujo 2: invitado sin registro previo, requiere aprobación del funcionario. */
    NO_ANUNCIADO("Invitado no anunciado"),
    /** Flujo 3: trabajador sin documento, requiere aprobación puntual. */
    CARNET_OLVIDADO("Trabajador con carnet olvidado");

    private final String etiqueta;

    EscenarioIngreso(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String toString() {
        return etiqueta;
    }
}
