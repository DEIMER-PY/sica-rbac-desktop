package com.acme.sica.report;

import java.time.LocalDateTime;
import java.util.List;

/** Reporte tabular independiente del formato de salida. */
public record TablaReporte(String titulo,
                           String subtitulo,
                           List<String> columnas,
                           List<List<String>> filas,
                           LocalDateTime generado,
                           String generadoPor) {

    @Override
    public String toString() {   // resumen corto para la bitácora
        return titulo + " (" + filas.size() + " filas)";
    }
}
