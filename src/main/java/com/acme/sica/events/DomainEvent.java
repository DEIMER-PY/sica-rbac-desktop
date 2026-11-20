package com.acme.sica.events;

import com.acme.sica.util.Json;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Evento de dominio. Se origina en un registro de la bitácora de auditoría, que actúa como
 * log de eventos compartido entre todas las instancias de SICA conectadas a la misma base de datos.
 */
public record DomainEvent(long auditId,
                          String accion,
                          Integer usuarioId,
                          String tabla,
                          Integer registroId,
                          String detalles,
                          LocalDateTime fecha) {

    public boolean is(String... acciones) {
        for (String a : acciones) {
            if (a.equals(accion)) {
                return true;
            }
        }
        return false;
    }

    public Optional<String> detalle(String key) {
        return Json.extract(detalles, key);
    }

    public Optional<Integer> detalleInt(String key) {
        return detalle(key).flatMap(v -> {
            try {
                return Optional.of(Integer.parseInt(v));
            } catch (NumberFormatException e) {
                return Optional.empty();
            }
        });
    }
}
