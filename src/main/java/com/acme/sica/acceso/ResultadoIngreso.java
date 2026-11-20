package com.acme.sica.acceso;

import com.acme.sica.model.Visita;

import java.util.List;

/**
 * Resultado de procesar un ingreso.
 *
 * @param visita             visita creada o actualizada
 * @param escenario          escenario aplicado
 * @param requiereAprobacion true si quedó pendiente del funcionario
 * @param avisos             mensajes informativos para el guarda (p. ej. visita anterior cerrada por el sistema)
 */
public record ResultadoIngreso(Visita visita,
                               EscenarioIngreso escenario,
                               boolean requiereAprobacion,
                               List<String> avisos) {
}
