package com.acme.sica.model;

import com.acme.sica.exception.BusinessException;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

/**
 * Patrón State (máquina de estados basada en enum): cada estado conoce a qué estados puede pasar.
 * Cualquier transición no definida aquí es rechazada, lo que protege la integridad del flujo de acceso.
 * Los ids coinciden con {@code visita_estados} en data.sql.
 */
public enum EstadoVisita implements DbValue {
    PENDIENTE(1, "Pendiente de Aprobacion", "Pendiente de aprobación"),
    PENDIENTE_OLVIDO(2, "Pendiente de Aprobacion por Olvido", "Pendiente (carnet olvidado)"),
    APROBADO(3, "Aprobado", "Aprobado"),
    RECHAZADO(4, "Rechazado", "Rechazado"),
    DENTRO(5, "Dentro", "Dentro"),
    FUERA(6, "Fuera", "Fuera"),
    CERRADA_SISTEMA(7, "Cerrada por Sistema (Salida Olvidada)", "Cerrada por sistema (salida olvidada)"),
    EXPIRADO(8, "Expirado", "Expirado");

    static {
        PENDIENTE.siguientes = EnumSet.of(APROBADO, RECHAZADO, EXPIRADO);
        PENDIENTE_OLVIDO.siguientes = EnumSet.of(APROBADO, RECHAZADO, EXPIRADO);
        APROBADO.siguientes = EnumSet.of(DENTRO, EXPIRADO);
        DENTRO.siguientes = EnumSet.of(FUERA, CERRADA_SISTEMA);
        RECHAZADO.siguientes = EnumSet.noneOf(EstadoVisita.class);
        FUERA.siguientes = EnumSet.noneOf(EstadoVisita.class);
        CERRADA_SISTEMA.siguientes = EnumSet.noneOf(EstadoVisita.class);
        EXPIRADO.siguientes = EnumSet.noneOf(EstadoVisita.class);
    }

    private final int id;
    private final String nombreDb;
    private final String etiqueta;
    private Set<EstadoVisita> siguientes;

    EstadoVisita(int id, String nombreDb, String etiqueta) {
        this.id = id;
        this.nombreDb = nombreDb;
        this.etiqueta = etiqueta;
    }

    public static EstadoVisita fromId(int id) {
        return Arrays.stream(values()).filter(e -> e.id == id).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Estado de visita desconocido: " + id));
    }

    public boolean puedePasarA(EstadoVisita destino) {
        return siguientes.contains(destino);
    }

    /** Valida la transición y devuelve el nuevo estado. */
    public EstadoVisita pasarA(EstadoVisita destino) {
        if (!puedePasarA(destino)) {
            throw new BusinessException("Transición no permitida: la visita está '" + etiqueta
                    + "' y no puede pasar a '" + destino.etiqueta + "'.");
        }
        return destino;
    }

    public boolean esPendiente() {
        return this == PENDIENTE || this == PENDIENTE_OLVIDO;
    }

    public boolean esFinal() {
        return siguientes.isEmpty();
    }

    public int id() {
        return id;
    }

    public String nombreDb() {
        return nombreDb;
    }

    @Override
    public Object dbValue() {
        return id;
    }

    @Override
    public String toString() {
        return etiqueta;
    }
}
