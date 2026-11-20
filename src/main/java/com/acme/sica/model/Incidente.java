package com.acme.sica.model;

import java.time.LocalDateTime;

public record Incidente(Integer id,
                        Integer visitaId,
                        String personaNombre,
                        Integer reportadoPorId,
                        String reportadoPorNombre,
                        LocalDateTime fecha,
                        String descripcion) implements Identificable {

    public Incidente conId(Integer nuevoId) {
        return new Incidente(nuevoId, visitaId, personaNombre, reportadoPorId, reportadoPorNombre, fecha, descripcion);
    }
}
