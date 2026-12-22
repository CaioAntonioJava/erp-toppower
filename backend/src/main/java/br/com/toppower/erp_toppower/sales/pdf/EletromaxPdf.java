package br.com.toppower.erp_toppower.sales.pdf;

import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder.FontStyle;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.InputStream;
import java.util.Base64;

/** Recursos da Eletromax empacotados no JAR, exclusivos dos PDFs da Materiais. */
final class EletromaxPdf {

    private EletromaxPdf() {}

    static String logoDataUri() {
        try (var logo = abrir("logo.png")) {
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(logo.readAllBytes());
        } catch (IOException ex) {
            throw new PdfGenerationException("Falha ao ler o logo da Eletromax.", ex);
        }
    }

    static void registrarFontes(PdfRendererBuilder builder) {
        // O PDFBox usa os pesos estáticos da Manrope. Incorpora apenas os glifos usados.
        builder.useFont(() -> abrir("Manrope-Medium.ttf"), "Manrope", 500, FontStyle.NORMAL, true);
        builder.useFont(() -> abrir("Manrope-Bold.ttf"), "Manrope", 700, FontStyle.NORMAL, true);
        builder.useFont(() -> abrir("Manrope-ExtraBold.ttf"), "Manrope", 800, FontStyle.NORMAL, true);
    }

    private static InputStream abrir(String arquivo) {
        try {
            return new ClassPathResource("pdf/eletromax/" + arquivo).getInputStream();
        } catch (IOException ex) {
            throw new PdfGenerationException("Falha ao abrir recurso da Eletromax: " + arquivo, ex);
        }
    }
}
