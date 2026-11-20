package com.acme.sica.report;

import java.util.Map;

/**
 * Indicadores calculados con la API Stream sobre las visitas del periodo.
 *
 * @param porEstado  visitas agrupadas por estado
 * @param porEmpresa visitas agrupadas por empresa destino
 * @param porHora    ingresos agrupados por hora del día (0-23)
 */
public record ResumenOperativo(long totalVisitas,
                               long dentroAhora,
                               long pendientes,
                               long salidasOlvidadas,
                               long incidentes,
                               double permanenciaPromedioMin,
                               Map<String, Long> porEstado,
                               Map<String, Long> porEmpresa,
                               Map<Integer, Long> porHora) {
}
