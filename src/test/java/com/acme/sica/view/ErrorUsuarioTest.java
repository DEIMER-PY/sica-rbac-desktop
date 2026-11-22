package com.acme.sica.view;

import com.acme.sica.exception.AccessDeniedException;
import com.acme.sica.exception.BusinessException;
import com.acme.sica.exception.ConstraintViolationException;
import com.acme.sica.exception.DataAccessException;
import org.junit.jupiter.api.Test;

import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.SQLTransientConnectionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ErrorUsuarioTest {

    @Test
    void un_documento_repetido_se_explica_sin_jerga_sql() {
        var sql = new SQLIntegrityConstraintViolationException(
                "Duplicate entry '1001' for key 'personas.documento_identidad'", "23000", 1062);
        ErrorUsuario e = ErrorUsuario.de(new ConstraintViolationException("Restricción", sql));

        assertEquals("Ese dato ya está registrado", e.titulo());
        assertTrue(e.mensaje().contains("documento identidad"));
        assertFalse(e.grave());
        assertNull(e.referencia());
    }

    @Test
    void sin_conexion_sugiere_revisar_el_servidor() {
        ErrorUsuario e = ErrorUsuario.de(new DataAccessException("x",
                new SQLTransientConnectionException("Connection is not available", "08001")));
        assertEquals("Sin conexión con la base de datos", e.titulo());
        assertNotNull(e.sugerencia());
    }

    @Test
    void los_errores_de_negocio_y_permisos_conservan_su_mensaje() {
        assertEquals("La persona tiene prohibición de ingreso",
                ErrorUsuario.de(new BusinessException("La persona tiene prohibición de ingreso")).mensaje());
        assertTrue(ErrorUsuario.de(new AccessDeniedException("GESTIONAR_USUARIOS")).mensaje().contains("GESTIONAR_USUARIOS"));
    }

    @Test
    void un_error_inesperado_lleva_codigo_de_referencia_y_detalle_tecnico() {
        ErrorUsuario e = ErrorUsuario.de(new IllegalStateException("boom"));
        assertTrue(e.referencia().matches("ERR-[0-9A-F]{4}"));
        assertTrue(e.sugerencia().contains(e.referencia()));
        assertTrue(e.tecnico().contains("IllegalStateException: boom"));
        assertTrue(e.grave());
    }
}
