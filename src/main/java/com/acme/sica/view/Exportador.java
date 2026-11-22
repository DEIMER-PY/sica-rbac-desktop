package com.acme.sica.view;

import com.acme.sica.report.ReportExporter;
import com.acme.sica.report.TablaReporte;
import com.acme.sica.service.ReporteService;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.awt.Desktop;
import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Supplier;

/** Flujo común de exportación: elegir archivo → generar en segundo plano → notificar y abrir. */
public final class Exportador {

    private Exportador() {
    }

    public static void exportar(Window owner, ReporteService service, Supplier<TablaReporte> reporte, ReportExporter formato,
                                String nombreBase) {
        FileChooser fc = new FileChooser();
        fc.setTitle("Exportar " + formato.nombre());
        fc.setInitialFileName(nombreBase + "-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
                + "." + formato.extension());
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(formato.nombre(), "*." + formato.extension()));
        File destino = fc.showSaveDialog(owner);
        if (destino == null) {
            return;
        }
        Fx.async(() -> service.exportar(reporte.get(), formato, destino.toPath()), path -> {
            Avisos.exito("Reporte exportado", path.getFileName() + " se guardó y se abrirá en su visor.");
            try {
                if (Desktop.isDesktopSupported()) {
                    Desktop.getDesktop().open(destino);
                }
            } catch (Exception ignored) {
                // abrir el archivo es una comodidad, no un requisito
            }
        });
    }
}
