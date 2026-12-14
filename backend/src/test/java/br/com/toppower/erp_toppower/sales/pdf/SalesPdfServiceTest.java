package br.com.toppower.erp_toppower.sales.pdf;

import br.com.toppower.erp_toppower.contract.dto.ContractClauseResponse;
import br.com.toppower.erp_toppower.contract.dto.ContractResponse;
import br.com.toppower.erp_toppower.contract.enums.ContractStatus;
import br.com.toppower.erp_toppower.sales.quotation.dto.QuotationItemResponse;
import br.com.toppower.erp_toppower.sales.quotation.dto.QuotationResponse;
import br.com.toppower.erp_toppower.sales.quotation.enums.DiscountType;
import br.com.toppower.erp_toppower.sales.quotation.enums.FreightType;
import br.com.toppower.erp_toppower.sales.quotation.enums.PaymentCondition;
import br.com.toppower.erp_toppower.sales.quotation.enums.QuotationStatus;
import br.com.toppower.erp_toppower.sales.salesorder.dto.SalesOrderItemResponse;
import br.com.toppower.erp_toppower.sales.salesorder.dto.SalesOrderResponse;
import br.com.toppower.erp_toppower.sales.salesorder.enums.SalesOrderStatus;
import br.com.toppower.erp_toppower.sales.technicalproposal.dto.TechnicalProposalConditionResponse;
import br.com.toppower.erp_toppower.sales.technicalproposal.dto.TechnicalProposalResponse;
import br.com.toppower.erp_toppower.sales.technicalproposal.dto.TechnicalProposalServiceItemResponse;
import br.com.toppower.erp_toppower.sales.technicalproposal.enums.TechnicalProposalStatus;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.Parameter;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.ValueSource;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Renderiza os DTOs da API com o mesmo mecanismo de templates usado em produção. */
@ParameterizedClass
@ValueSource(booleans = {false, true})
class SalesPdfServiceTest {

    @Parameter
    boolean materiais;

    private static final LocalDate DATA = LocalDate.of(2026, 12, 14);
    private static final String CLIENTE = "Indústria de Equipamentos e Soluções em Automação Industrial Ltda.";
    private final Map<String, Object> modelo = new HashMap<>();
    private SalesPdfService service;

    @BeforeEach
    void configurar() {
        var resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        resolver.setCacheable(false);
        var engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        service = new SalesPdfService(engine);

        modelo.put("issuer", materiais ? new IssuerView(
                "TOP POWER MATERIAIS LTDA ME", "TOP POWER MATERIAIS", "59530698000108",
                "671.700.534.116", "62965010", "(19) 0000-0000", "contato@example.com", null, null,
                List.of("Rua João Ravagnani, 36", "Jardim Residencial Ravagnani", "Sumaré/SP - CEP 13171-456"))
                : new IssuerView(
                "TOP POWER ENGENHARIA E COMÉRCIO DE MATERIAIS ELÉTRICOS LTDA.",
                "Top Power Engenharia", "13.433.616/0001-06", "000.000.000.000", "12345",
                "(19) 0000-0000", "contato@example.com", null, null,
                List.of("Av. das Indústrias, 120", "Distrito Industrial", "Sumaré/SP - CEP 13000-000")));
        modelo.put("productNames", Map.of(
                1L, "Disjuntor termomagnético tripolar 63 A - curva C",
                2L, "Quadro de distribuição de sobrepor para 36 disjuntores com barramento trifásico",
                3L, "Cabo de cobre flexível 750 V - 6 mm²"));
        modelo.put("productCodes", Map.of(1L, "DIS-063", 2L, "QD-036", 3L, "CAB-006"));
    }

    @Test
    void propostaComercialCabeEmUmaPaginaComDescontoFreteEObservacoes() throws IOException {
        var itens = List.of(item(1, 4, "120.00"), item(2, 1, "1520.00"), item(3, 100, "10.00"));
        modelo.put("quotation", new QuotationResponse(
                1L, 1500L, DATA, null, 1L, QuotationResponse.ClientType.COMPANY,
                CLIENTE, "EMP001", "João Martins", 1L, "Ana Souza", itens,
                DiscountType.PERCENT, new BigDecimal("5.00"), 15, PaymentCondition.BOLETO_30_DIAS,
                "<p>Entrega mediante agendamento.<br>Materiais com garantia de fábrica.<br />"
                        + "Atendimento de segunda a sexta.</p>",
                FreightType.CIF, new BigDecimal("45.90"), 1L, "Transportadora Regional",
                new BigDecimal("13.57"), QuotationStatus.ATIVA, new BigDecimal("3000.00"),
                new BigDecimal("2895.90"), new BigDecimal("150.00"), 105, null, null, null, null));

        try (var pdf = renderizar("quotation")) {
            assertEquals(1, pdf.getNumberOfPages());
            String texto = texto(pdf, 1);
            assertTrue(texto.contains("João Martins"));
            assertTrue(texto.contains("barramento trifásico"));
            assertTrue(texto.contains("2.895,90"));
            assertTrue(texto.contains("garantia de fábrica"));
            assertTrue(texto.contains("Atendimento de segunda a sexta"));
            assertFalse(texto.contains("13,57"), "A margem é interna");
        }
    }

    private QuotationItemResponse item(long id, int quantidade, String preco) {
        var valor = new BigDecimal(preco);
        var qtd = BigDecimal.valueOf(quantidade);
        var total = valor.multiply(qtd);
        return new QuotationItemResponse(id, id, qtd, valor, valor, total, null, total);
    }

    @Test
    void pedidoExtensoRepeteCabecalhoEIdentificacaoSemPerderItens() throws IOException {
        var valor = new BigDecimal("1234567.89");
        var itens = IntStream.rangeClosed(1, 48)
                .mapToObj(i -> new SalesOrderItemResponse((long) i, 2L, BigDecimal.ONE,
                        valor, valor, valor, null, valor)).toList();
        var total = valor.multiply(BigDecimal.valueOf(itens.size()));
        modelo.put("order", new SalesOrderResponse(
                1L, "PV", 2800L, 2026, "PV-2800-2026", DATA, null, 1L,
                SalesOrderResponse.ClientType.COMPANY, CLIENTE, "EMP001", null, 1L, "Ana Souza", itens,
                null, null, PaymentCondition.PIX, null, FreightType.FOB, null, null, null,
                SalesOrderStatus.ABERTO, 1L, 1500L, null, total, total, BigDecimal.ZERO, 48,
                null, null, null, null));

        try (var pdf = renderizar("sales-order")) {
            assertTrue(pdf.getNumberOfPages() > 1);
            int contagem = 0;
            for (int i = 1; i <= pdf.getNumberOfPages(); i++) {
                String texto = texto(pdf, i);
                assertTrue(texto.contains("PV-2800-2026"));
                if (texto.contains("QD-036")) {
                    assertTrue(texto.contains("Preço unitário"));
                    contagem += texto.split("QD-036", -1).length - 1;
                }
            }
            assertEquals(itens.size(), contagem);
            assertTrue(texto(pdf, pdf.getNumberOfPages()).contains("59.259.258,72"));
        }
    }

    @Test
    void propostaTecnicaMantemServicosCondicoesERevisao() throws IOException {
        var valor = new BigDecimal("4250.00");
        var servicos = List.of(new TechnicalProposalServiceItemResponse(1L,
                "<p>Inspeção dos quadros de distribuição e testes de continuidade.</p>"
                        + "<ul><li>Levantamento em campo</li><li>Relatório fotográfico</li></ul>",
                valor, null, 1L));
        var condicoes = List.of(new TechnicalProposalConditionResponse(1L, "Prazo de execução",
                "Até 10 dias úteis após a aprovação da proposta.", 1));
        modelo.put("serviceTemplateNames", Map.of(1L, "Inspeção elétrica"));
        String prefixo = materiais ? "PL" : "PT";
        modelo.put("proposal", new TechnicalProposalResponse(
                1L, prefixo, 1L, 2026, prefixo + "-001-2026", null, 1L, TechnicalProposalResponse.ClientType.COMPANY,
                CLIENTE, "EMP001", null, "<p>Avaliação das instalações da unidade industrial.</p>",
                2, "Eng. Roberto Lima", "roberto@example.com", "(19) 90000-0000",
                TechnicalProposalStatus.EM_ANDAMENTO, DATA, null, servicos, List.of(), condicoes,
                null, null, null, null, null, null, null, null, null, null, null,
                valor, BigDecimal.ZERO, valor, BigDecimal.ZERO, valor, null, null, null, null));

        try (var pdf = renderizar("technical-proposal")) {
            assertEquals(1, pdf.getNumberOfPages());
            String texto = texto(pdf, 1);
            assertTrue(texto.contains("Revisão 2"));
            assertTrue(texto.contains("Inspeção elétrica"));
            assertTrue(texto.contains("Relatório fotográfico"));
            assertTrue(texto.contains("Prazo de execução"));
            assertTrue(texto.contains("4.250,00"));
            assertFalse(texto.contains("EM_ANDAMENTO"));
        }
    }

    @Test
    void contratoComClausulaLongaPreservaTextoESigiloDosCamposInternos() throws IOException {
        String conteudo = IntStream.rangeClosed(1, 36)
                .mapToObj(i -> "<p>1." + i + ". A equipe deverá registrar os serviços executados"
                        + " e encaminhar o relatório de conclusão ao responsável pelo acompanhamento da obra.</p>")
                .collect(Collectors.joining());
        var clausulas = List.of(
                new ContractClauseResponse(1L, 1, "CLÁUSULA PRIMEIRA - DO OBJETO", conteudo, null, null, null),
                new ContractClauseResponse(2L, 2, "CLÁUSULA SEGUNDA - DA ENTREGA",
                        "<p>Entrega dos relatórios em formato digital.</p>", null, null, null));
        String prefixo = materiais ? "CL" : "CT";
        modelo.put("contract", new ContractResponse(
                1L, prefixo, 1L, 2026, prefixo + "-001-2026", null, 1L, "COMPANY", "Luz & Energia", "EMP001",
                "Contrato de prestação de serviços", "Serviços de engenharia elétrica para Luz & Energia.",
                ContractStatus.ATIVO, DATA, new BigDecimal("9731.55"), PaymentCondition.PIX,
                null, null, null, null, null, clausulas));

        try (var pdf = renderizar("contract")) {
            assertTrue(pdf.getNumberOfPages() > 1);
            assertTrue(texto(pdf, 1).contains("para Luz & Energia."));
            String texto = new PDFTextStripper().getText(pdf);
            assertTrue(texto.contains("1.36."));
            assertTrue(texto.contains("Entrega dos relatórios"));
            assertFalse(texto.contains("9.731,55"));
            assertFalse(texto.contains("PIX"));
        }
    }

    private PDDocument renderizar(String nome) throws IOException {
        var bytes = service.render("pdf/" + nome, modelo);
        // Mantém as amostras disponíveis para inspeção visual local.
        String prefixo = materiais ? "pdf_eletromax_" : "pdf_";
        Files.write(Path.of("target", prefixo + nome + ".pdf"), bytes);
        return PDDocument.load(bytes);
    }

    private String texto(PDDocument pdf, int pagina) throws IOException {
        var papel = pdf.getPage(pagina - 1).getMediaBox();
        assertEquals(PDRectangle.A4.getWidth(), papel.getWidth(), 1);
        assertEquals(PDRectangle.A4.getHeight(), papel.getHeight(), 1);
        var leitor = new PDFTextStripper() {
            @Override
            protected void processTextPosition(TextPosition caractere) {
                // O texto extraído pode incluir preços que saíram da área impressa.
                assertTrue(caractere.getX() >= 40 && caractere.getEndX() <= papel.getWidth() - 40,
                        "Texto fora das margens laterais da página " + pagina);
                super.processTextPosition(caractere);
            }
        };
        leitor.setStartPage(pagina);
        leitor.setEndPage(pagina);
        String texto = leitor.getText(pdf).replaceAll("\\s+", " ");
        assertTrue(texto.contains("Página " + pagina + " de " + pdf.getNumberOfPages()));
        assertEquals(materiais, texto.contains("Eletromax · "));
        if (pagina == 1) {
            var recursos = pdf.getPage(0).getResources();
            assertEquals(materiais, recursos.getXObjectNames().iterator().hasNext(), "Logo no cabeçalho");
            boolean manrope = false;
            for (var nome : recursos.getFontNames()) {
                var fonte = recursos.getFont(nome);
                if (fonte.getName().contains("Manrope") && fonte.isEmbedded()) manrope = true;
            }
            assertEquals(materiais, manrope, "Fonte da Eletromax");
            assertTrue(texto.contains(materiais ? "59.530.698/0001-08" : "13.433.616/0001-06"));
            assertTrue(texto.contains(materiais ? "TOP POWER MATERIAIS LTDA ME" : "Top Power Engenharia"));
        }
        return texto;
    }
}
