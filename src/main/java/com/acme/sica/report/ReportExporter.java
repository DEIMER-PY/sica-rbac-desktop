package com.acme.sica.report;

import java.io.IOException;
import java.nio.file.Path;

/** Patrón Strategy para el formato de exportación (CSV, PDF, ...). */
public interface ReportExporter {

    String nombre();

    String extension();

    void exportar(TablaReporte reporte, Path destino) throws IOException;
}
