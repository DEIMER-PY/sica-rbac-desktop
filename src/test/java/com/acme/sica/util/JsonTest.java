package com.acme.sica.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonTest {

    @Test
    void construyeYExtraeValores() {
        String json = Json.obj().put("empresa_id", 3).put("nombre", "Ana \"La\" Ruiz").put("nulo", null).toString();

        assertEquals("{\"empresa_id\":3,\"nombre\":\"Ana \\\"La\\\" Ruiz\"}", json);
        assertEquals("3", Json.extract(json, "empresa_id").orElseThrow());
        assertEquals("Ana \"La\" Ruiz", Json.extract(json, "nombre").orElseThrow());
        assertTrue(Json.extract(json, "nulo").isEmpty());
        assertTrue(Json.extract(null, "x").isEmpty());
    }
}
