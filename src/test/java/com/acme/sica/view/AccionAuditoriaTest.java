package com.acme.sica.view;

import com.acme.sica.events.AuditActions;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccionAuditoriaTest {

    @Test
    void todasLasAccionesAuditadasTienenTextoPropio() throws IllegalAccessException {
        for (Field f : AuditActions.class.getFields()) {
            if (Modifier.isStatic(f.getModifiers()) && f.getType() == String.class) {
                String codigo = (String) f.get(null);
                AccionAuditoria a = AccionAuditoria.de(codigo);
                assertFalse(a.texto().contains("_"), codigo);
                // el ícono genérico solo lo reciben acciones que no están en el catálogo
                assertFalse(a.icono() == org.kordamp.ikonli.feather.Feather.ACTIVITY, "sin traducción: " + codigo);
            }
        }
    }

    @Test
    void lasAlertasSeDistinguenDeLosAccesos() {
        assertEquals(AccionAuditoria.Categoria.ALERTAS, AccionAuditoria.de(AuditActions.INGRESO_DENEGADO).categoria());
        assertEquals(AccionAuditoria.Categoria.ACCESOS, AccionAuditoria.de(AuditActions.CHECK_IN).categoria());
        assertEquals(AccionAuditoria.Categoria.EVACUACION, AccionAuditoria.de("EVACUACION_NUEVA").categoria());
    }

    @Test
    void losDetallesJsonSeVuelvenLegibles() {
        Map<String, String> d = AccionAuditoria.detalles(
                "{\"persona_id\":9,\"documento\":\"1076\",\"motivo\":\"dice \\\"hola\\\"\",\"placa\":null}");
        assertEquals("9", d.get("Persona id"));
        assertEquals("1076", d.get("Documento"));
        assertEquals("dice \"hola\"", d.get("Motivo"));
        assertFalse(d.containsKey("Placa"));
        assertTrue(AccionAuditoria.resumen("texto libre").contains("texto libre"));
        assertTrue(AccionAuditoria.detalles(null).isEmpty());
    }

    @Test
    void elResumenOmiteElIdCuandoHayNombre() {
        String r = AccionAuditoria.resumen("{\"persona_id\": 14, \"persona\": \"Lucas Prieto\", \"documento\": \"5005005004\"}");
        assertTrue(r.startsWith("Persona: Lucas Prieto"), r);
        assertTrue(!r.contains("Persona id"), r);
        assertTrue(AccionAuditoria.resumen("{\"persona_id\": 14}").contains("Persona id: 14"));
    }
}
