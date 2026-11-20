package com.acme.sica.acceso;

import com.acme.sica.model.Persona;
import com.acme.sica.model.Visita;

import java.util.Optional;

/**
 * Lo que ve el guarda al buscar un documento: la persona, su situación actual y el escenario sugerido.
 */
public record FichaAcceso(Persona persona,
                          EscenarioIngreso escenarioSugerido,
                          Optional<Visita> visitaAbierta,
                          Optional<Visita> visitaPendiente,
                          Optional<Visita> visitaAprobadaHoy) {

    public boolean autorizado() {
        return !persona.bloqueada() && visitaAprobadaHoy.isPresent();
    }
}
