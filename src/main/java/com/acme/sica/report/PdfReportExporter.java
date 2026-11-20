package com.acme.sica.report;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import java.awt.Color;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Exporta a PDF horizontal con encabezado, tabla con filas alternas y pie de generación. */
public class PdfReportExporter implements ReportExporter {

    private static final Color PRIMARIO = new Color(37, 99, 235);
    private static final Color ALTERNA = new Color(241, 245, 249);

    @Override
    public String nombre() {
        return "PDF";
    }

    @Override
    public String extension() {
        return "pdf";
    }

    @Override
    public String toString() {
        return nombre();
    }

    @Override
    public void exportar(TablaReporte r, Path destino) throws IOException {
        Document doc = new Document(PageSize.A4.rotate(), 28, 28, 28, 28);
        try (OutputStream out = Files.newOutputStream(destino)) {
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, PRIMARIO);
            Font sub = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.DARK_GRAY);
            Font head = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);
            Font cell = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.BLACK);

            doc.add(new Paragraph("SICA · " + r.titulo(), titulo));
            if (r.subtitulo() != null) {
                doc.add(new Paragraph(r.subtitulo(), sub));
            }
            doc.add(new Paragraph("Generado: " + r.generado().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                    + " por " + r.generadoPor() + " · " + r.filas().size() + " registros", sub));
            doc.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(r.columnas().size());
            table.setWidthPercentage(100);
            table.setHeaderRows(1);
            r.columnas().forEach(c -> {
                PdfPCell h = new PdfPCell(new Phrase(c, head));
                h.setBackgroundColor(PRIMARIO);
                h.setPadding(5);
                table.addCell(h);
            });
            for (int i = 0; i < r.filas().size(); i++) {
                List<String> fila = r.filas().get(i);
                Color fondo = i % 2 == 0 ? Color.WHITE : ALTERNA;
                fila.forEach(v -> {
                    PdfPCell c = new PdfPCell(new Phrase(v == null ? "" : v, cell));
                    c.setBackgroundColor(fondo);
                    c.setPadding(4);
                    c.setVerticalAlignment(Element.ALIGN_MIDDLE);
                    table.addCell(c);
                });
            }
            doc.add(table);
            doc.close();   // debe cerrarse antes que el OutputStream para escribir el pie del PDF
        } catch (DocumentException e) {
            throw new IOException("No se pudo generar el PDF", e);
        }
    }
}
