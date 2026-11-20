package com.acme.sica.service.impl;

import com.acme.sica.exception.BusinessException;
import com.acme.sica.exception.DataAccessException;

import java.sql.SQLIntegrityConstraintViolationException;
import java.util.regex.Pattern;

/** Reglas de validación reutilizables por los servicios. */
final class Validaciones {

    private static final Pattern EMAIL = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");
    private static final Pattern DOCUMENTO = Pattern.compile("^[A-Za-z0-9-]{5,20}$");
    private static final Pattern PLACA = Pattern.compile("^[A-Z0-9-]{4,10}$");

    private Validaciones() {
    }

    static String texto(String valor, String campo, int max) {
        if (valor == null || valor.isBlank()) {
            throw new BusinessException("El campo '" + campo + "' es obligatorio.");
        }
        if (valor.trim().length() > max) {
            throw new BusinessException("El campo '" + campo + "' admite máximo " + max + " caracteres.");
        }
        return valor.trim();
    }

    static String email(String valor) {
        String v = texto(valor, "correo", 100).toLowerCase();
        if (!EMAIL.matcher(v).matches()) {
            throw new BusinessException("El correo no tiene un formato válido.");
        }
        return v;
    }

    static String documento(String valor) {
        String v = texto(valor, "documento", 20);
        if (!DOCUMENTO.matcher(v).matches()) {
            throw new BusinessException("El documento debe tener entre 5 y 20 caracteres alfanuméricos.");
        }
        return v;
    }

    static String placaOpcional(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String v = valor.trim().toUpperCase();
        if (!PLACA.matcher(v).matches()) {
            throw new BusinessException("La placa debe tener entre 4 y 10 caracteres (letras, números o guion).");
        }
        return v;
    }

    static void password(String valor) {
        if (valor == null || valor.length() < 8 || !valor.matches(".*\\d.*") || !valor.matches(".*[A-Za-z].*")) {
            throw new BusinessException("La contraseña debe tener al menos 8 caracteres, con letras y números.");
        }
    }

    /** Ejecuta un borrado traduciendo violaciones de llave foránea a un mensaje de negocio. */
    static void borrar(Runnable delete, String entidad) {
        try {
            delete.run();
        } catch (DataAccessException e) {
            if (e.getCause() instanceof SQLIntegrityConstraintViolationException) {
                throw new BusinessException("No se puede eliminar " + entidad
                        + " porque tiene registros asociados (visitas, usuarios o incidentes).");
            }
            throw e;
        }
    }

    /** Traduce violaciones de unicidad a un mensaje de negocio. */
    static <T> T unico(java.util.function.Supplier<T> op, String mensaje) {
        try {
            return op.get();
        } catch (DataAccessException e) {
            if (e.getCause() instanceof SQLIntegrityConstraintViolationException) {
                throw new BusinessException(mensaje);
            }
            throw e;
        }
    }
}
