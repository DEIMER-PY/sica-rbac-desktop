package com.acme.sica.model;

/** Valor con el que un enum del modelo se persiste en la base de datos (id o texto). */
public interface DbValue {
    Object dbValue();
}
