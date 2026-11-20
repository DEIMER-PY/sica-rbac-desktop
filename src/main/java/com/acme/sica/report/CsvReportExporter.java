package com.acme.sica.report;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/** CSV con separador ';' y BOM UTF-8 para que Excel muestre bien las tildes. */
public class CsvReportExporter implements ReportExporter {

    @Override
    public String nombre() {
        return "CSV (Excel)";
    }

    @Override
    public String extension() {
        return "csv";
    }

    @Override
    public void exportar(TablaReporte r, Path destino) throws IOException {
        try (Writer w = Files.newBufferedWriter(destino, StandardCharsets.UTF_8)) {
            w.write('﻿');
            w.write(linea(r.columnas()));
            for (List<String> fila : r.filas()) {
                w.write(linea(fila));
            }
        }
    }

    @Override
    public String toString() {
        return nombre();
    }

    private static String linea(List<String> celdas) {
        return celdas.stream().map(CsvReportExporter::escapar).collect(Collectors.joining(";")) + "\r\n";
    }

    static String escapar(String v) {
        if (v == null) {
            return "";
        }
        // Evita inyección de fórmulas al abrir en hojas de cálculo
        String s = v.matches("^[=+\\-@].*") ? "'" + v : v;
        return s.contains(";") || s.contains("\"") || s.contains("\n") ? "\"" + s.replace("\"", "\"\"") + "\"" : s;
    }
}
