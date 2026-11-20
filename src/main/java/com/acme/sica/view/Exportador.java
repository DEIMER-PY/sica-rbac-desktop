package com.acme.sica.view;

import com.acme.sica.report.ReportExporter;
import com.acme.sica.report.TablaReporte;
import com.acme.sica.service.ReporteService;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import org.controlsfx.control.Notifications;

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
            Notifications.create().title("Reporte exportado").text(path.getFileName().toString())
                    .owner(owner).showConfirm();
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
