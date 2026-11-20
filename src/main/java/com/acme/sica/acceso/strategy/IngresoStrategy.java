package com.acme.sica.acceso.strategy;

import com.acme.sica.acceso.ContextoIngreso;
import com.acme.sica.acceso.EscenarioIngreso;

/**
 * Patrón Strategy: cada escenario de ingreso es un algoritmo intercambiable.
 * Agregar un escenario nuevo (p. ej. contratistas) = crear una clase nueva, sin tocar las existentes (OCP).
 */
public interface IngresoStrategy {

    EscenarioIngreso escenario();

    void ejecutar(ContextoIngreso ctx);
}
