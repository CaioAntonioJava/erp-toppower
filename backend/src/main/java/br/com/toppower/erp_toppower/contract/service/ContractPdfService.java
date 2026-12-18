package br.com.toppower.erp_toppower.contract.service;

import br.com.toppower.erp_toppower.contract.dto.ContractResponse;
import br.com.toppower.erp_toppower.sales.pdf.PdfModelBuilder;
import br.com.toppower.erp_toppower.sales.pdf.SalesPdfService;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Orquestra a geração do PDF de um contrato de prestação de serviços.
 *
 * <p>Reusa o {@link ContractService#getById} para carregar o contrato
 * (com cliente e cláusulas) e inclui os dados da organização ativa.</p>
 */
@Service
public class ContractPdfService {

    private final ContractService contractService;
    private final SalesPdfService salesPdfService;
    private final PdfModelBuilder pdfModelBuilder;

    public ContractPdfService(ContractService contractService,
                              SalesPdfService salesPdfService,
                              PdfModelBuilder pdfModelBuilder) {
        this.contractService = contractService;
        this.salesPdfService = salesPdfService;
        this.pdfModelBuilder = pdfModelBuilder;
    }

    /**
     * Renderiza o PDF (A4) do contrato.
     *
     * @param id ID do contrato
     * @return bytes do PDF gerado
     */
    public byte[] renderPdf(Long id) {
        ContractResponse contract = contractService.getById(id);

        Map<String, Object> model = pdfModelBuilder.buildBaseModel();
        model.put("contract", contract);

        return salesPdfService.render("pdf/contract", model);
    }
}
