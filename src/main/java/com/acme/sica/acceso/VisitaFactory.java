package com.acme.sica.acceso;

import com.acme.sica.model.EstadoVisita;
import com.acme.sica.model.Persona;
import com.acme.sica.model.Visita;

import java.security.SecureRandom;
import java.time.LocalDateTime;

/**
 * Patrón Factory: centraliza cómo nace una visita en cada escenario (estado inicial, código de pase,
 * fechas), de modo que estrategias y servicios no repitan esas reglas.
 */
public class VisitaFactory {

    private static final String ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // sin caracteres ambiguos
    private final SecureRandom random = new SecureRandom();

    /** Flujo 1: pre-registro hecho por un funcionario; nace aprobada. */
    public Visita preRegistro(Persona persona, Integer empresaId, Integer funcionarioId,
                              LocalDateTime fechaProgramada, String motivo, String placa) {
        return Visita.builder()
                .persona(persona)
                .estado(EstadoVisita.APROBADO)
                .aprobadaPor(funcionarioId, null)
                .empresaDestino(empresaId, null)
                .fechaProgramada(fechaProgramada)
                .motivo(motivo)
                .vehiculoPlaca(placa)
                .codigoPase(nuevoCodigo())
                .creadoPor(funcionarioId)
                .build();
    }

    /** Flujos 2 y 3: solicitud en portería pendiente de aprobación. */
    public Visita solicitudPendiente(Persona persona, EscenarioIngreso escenario, Integer empresaId,
                                     String placa, String motivo, Integer creadoPor) {
        EstadoVisita estado = escenario == EscenarioIngreso.CARNET_OLVIDADO
                ? EstadoVisita.PENDIENTE_OLVIDO : EstadoVisita.PENDIENTE;
        return Visita.builder()
                .persona(persona)
                .estado(estado)
                .empresaDestino(empresaId, null)
                .vehiculoPlaca(placa)
                .motivo(motivo)
                .codigoPase(nuevoCodigo())
                .creadoPor(creadoPor)
                .build();
    }

    /** Trabajador con carnet: entra directamente. */
    public Visita ingresoDirecto(Persona persona, LocalDateTime ahora, String placa, Integer creadoPor) {
        return Visita.builder()
                .persona(persona)
                .estado(EstadoVisita.DENTRO)
                .fechaEntrada(ahora)
                .empresaDestino(persona.empresaId(), persona.empresaNombre())
                .vehiculoPlaca(placa)
                .motivo("Jornada laboral")
                .creadoPor(creadoPor)
                .build();
    }

    public String nuevoCodigo() {
        StringBuilder sb = new StringBuilder("P-");
        for (int i = 0; i < 8; i++) {
            sb.append(ALFABETO.charAt(random.nextInt(ALFABETO.length())));
        }
        return sb.toString();
    }
}
