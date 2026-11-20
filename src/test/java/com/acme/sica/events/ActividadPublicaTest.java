package com.acme.sica.events;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ActividadPublicaTest {

    private static DomainEvent evento(String accion, String detalles) {
        return new DomainEvent(1, accion, 1, "visitas", 7, detalles, LocalDateTime.now());
    }

    @Test
    void anonimiza_nombres_para_pantallas_publicas() {
        assertEquals("Ana R.", ActividadPublica.anonimizar("Ana Ruiz Pérez"));
        assertEquals("Ana", ActividadPublica.anonimizar("Ana"));
        assertEquals("Un visitante", ActividadPublica.anonimizar("  "));
    }

    @Test
    void describe_solo_eventos_publicables_sin_datos_sensibles() {
        String texto = ActividadPublica.describir(evento(AuditActions.APROBACION_VISITA,
                "{\"persona\":\"Mariana Castro Díaz\",\"documento\":\"5550001112\"}")).orElseThrow();
        assertEquals("Ingreso aprobado para Mariana C.", texto);
        assertTrue(ActividadPublica.describir(evento(AuditActions.LOGIN_EXITOSO, "{\"email\":\"a@b.c\"}")).isEmpty());
    }
}
