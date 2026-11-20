package com.acme.sica.model;

public record Rol(Integer id, String nombre) implements Identificable {

    public static final String SUPERUSUARIO = "Superusuario";
    public static final String SUPERVISOR = "Supervisor de Seguridad";
    public static final String GUARDA = "Guarda de Seguridad";
    public static final String FUNCIONARIO = "Funcionario de Empresa";
    /** Identidad técnica del portal móvil de autoservicio (mínimo privilegio). */
    public static final String KIOSCO = "Kiosco de Autoservicio";

    @Override
    public String toString() {
        return nombre;
    }
}
