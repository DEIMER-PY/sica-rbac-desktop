package com.acme.sica.model;

/** Entidad con identificador; permite al proxy de auditoría conocer el registro afectado. */
public interface Identificable {
    Integer id();
}
