package com.acme.sica.events;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EventBusTest {

    private static DomainEvent evento(String accion) {
        return new DomainEvent(1, accion, 1, "visitas", 10, "{\"empresa_destino_id\":2}", LocalDateTime.now());
    }

    @Test
    void notificaSoloASuscriptoresInteresadosYPermiteCancelar() {
        EventBus bus = EventBus.get();
        List<String> recibidos = new ArrayList<>();

        try (EventBus.Subscription s = bus.subscribe(e -> recibidos.add(e.accion()), AuditActions.SOLICITUD_INGRESO)) {
            bus.publish(evento(AuditActions.SOLICITUD_INGRESO));
            bus.publish(evento(AuditActions.CHECK_OUT));
        }
        bus.publish(evento(AuditActions.SOLICITUD_INGRESO));

        assertEquals(List.of(AuditActions.SOLICITUD_INGRESO), recibidos);
    }

    @Test
    void unSuscriptorQueFallaNoAfectaALosDemas() {
        EventBus bus = EventBus.get();
        List<Integer> empresas = new ArrayList<>();
        try (var a = bus.subscribe(e -> true, e -> { throw new IllegalStateException("boom"); });
             var b = bus.subscribe(e -> true, e -> empresas.add(e.detalleInt("empresa_destino_id").orElse(-1)))) {
            bus.publish(evento(AuditActions.CHECK_IN));
        }
        assertEquals(List.of(2), empresas);
    }
}
