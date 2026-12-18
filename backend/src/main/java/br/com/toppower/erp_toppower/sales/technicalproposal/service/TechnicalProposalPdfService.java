package br.com.toppower.erp_toppower.sales.technicalproposal.service;

import br.com.toppower.erp_toppower.product.dto.ProductResponse;
import br.com.toppower.erp_toppower.product.service.ProductService;
import br.com.toppower.erp_toppower.sales.pdf.PdfModelBuilder;
import br.com.toppower.erp_toppower.sales.pdf.SalesPdfService;
import br.com.toppower.erp_toppower.sales.technicalproposal.dto.TechnicalProposalResponse;
import br.com.toppower.erp_toppower.servicetemplate.service.ServiceTemplateService;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Orquestra a geração do PDF de uma proposta técnica.
 *
 * <p>Mesma estratégia do {@code QuotationPdfService}: reusa o
 * {@link TechnicalProposalService#getById} (não duplica lógica de
 * montagem do response) e apenas hidrata os dados complementares
 * (nomes/códigos de produtos) que o template Thymeleaf precisa.</p>
 */
@Service
public class TechnicalProposalPdfService {

    private final TechnicalProposalService technicalProposalService;
    private final ProductService productService;
    private final ServiceTemplateService serviceTemplateService;
    private final SalesPdfService salesPdfService;
    private final PdfModelBuilder pdfModelBuilder;

    public TechnicalProposalPdfService(TechnicalProposalService technicalProposalService,
                                       ProductService productService,
                                       ServiceTemplateService serviceTemplateService,
                                       SalesPdfService salesPdfService,
                                       PdfModelBuilder pdfModelBuilder) {
        this.technicalProposalService = technicalProposalService;
        this.productService = productService;
        this.serviceTemplateService = serviceTemplateService;
        this.salesPdfService = salesPdfService;
        this.pdfModelBuilder = pdfModelBuilder;
    }

    /**
     * Renderiza o PDF (A4) da proposta técnica.
     *
     * @param id ID da proposta
     * @return bytes do PDF gerado
     */
    public byte[] renderPdf(Long id) {
        TechnicalProposalResponse proposal = technicalProposalService.getById(id);

        Map<String, Object> model = pdfModelBuilder.buildBaseModel();
        model.put("proposal", proposal);
        model.put("productNames", resolveProductField(proposal, ProductResponse::name));
        model.put("productCodes", resolveProductField(proposal, p -> p.code() != null ? p.code() : "—"));
        model.put("serviceTemplateNames", resolveServiceTemplateNames(proposal));

        return salesPdfService.render("pdf/technical-proposal", model);
    }

    private Map<Long, String> resolveServiceTemplateNames(TechnicalProposalResponse proposal) {
        Map<Long, String> result = new HashMap<>();
        if (proposal.serviceItems() == null) return result;
        for (var item : proposal.serviceItems()) {
            Long templateId = item.serviceTemplateId();
            if (templateId == null || result.containsKey(templateId)) continue;
            try {
                var template = serviceTemplateService.getById(templateId);
                result.put(templateId, template.name());
            } catch (RuntimeException ex) {
                // template removido ou inacessível — segue sem nome
            }
        }
        return result;
    }

    private Map<Long, String> resolveProductField(TechnicalProposalResponse proposal,
                                                   Function<ProductResponse, String> extractor) {
        Map<Long, String> result = new HashMap<>();
        if (proposal.productItems() == null) return result;
        for (var item : proposal.productItems()) {
            Long productId = item.productId();
            if (productId == null || result.containsKey(productId)) continue;
            try {
                ProductResponse p = productService.getById(productId);
                result.put(productId, extractor.apply(p));
            } catch (RuntimeException ex) {
                // produto removido ou inacessível — segue sem nome
            }
        }
        return result;
    }
}
