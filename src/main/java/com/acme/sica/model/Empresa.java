package com.acme.sica.model;

public record Empresa(Integer id, String nombre, String contactoPrincipal) implements Identificable {

    public Empresa conId(Integer nuevoId) {
        return new Empresa(nuevoId, nombre, contactoPrincipal);
    }

    @Override
    public String toString() {
        return nombre;
    }
}
