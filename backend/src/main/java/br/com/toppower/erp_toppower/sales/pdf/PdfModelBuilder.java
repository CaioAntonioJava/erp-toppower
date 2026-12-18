package br.com.toppower.erp_toppower.sales.pdf;

import br.com.toppower.erp_toppower.organization.dto.OrganizationResponse;
import br.com.toppower.erp_toppower.organization.entity.Organization;
import br.com.toppower.erp_toppower.organization.exception.OrganizationNotFoundException;
import br.com.toppower.erp_toppower.organization.repository.OrganizationRepository;
import br.com.toppower.erp_toppower.organization.mapper.OrganizationMapper;
import br.com.toppower.erp_toppower.common.context.OrganizationContext;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Constrói o {@code Map<String, Object>} que alimenta os templates
 * Thymeleaf dos PDFs (cotação, proposta técnica, pedido de venda e contrato).
 *
 * <p>Centraliza a leitura da Organization ativa via
 * {@link OrganizationContext} para que os endpoints fiquem limpos e o
 * template receba um {@link IssuerView} já pronto para renderizar.</p>
 */
@Component
public class PdfModelBuilder {

    private final OrganizationRepository organizationRepository;
    private final ImageEmbedder imageEmbedder;

    public PdfModelBuilder(OrganizationRepository organizationRepository,
                           ImageEmbedder imageEmbedder) {
        this.organizationRepository = organizationRepository;
        this.imageEmbedder = imageEmbedder;
    }

    /**
     * Monta o envelope padrão de modelo para qualquer template de PDF.
     * Inclui {@code issuer} (dados da Organization) e {@code generatedAt}
     * (timestamp de geração).
     * Campos específicos de cada documento (cliente, itens, totais…)
     * devem ser adicionados pelo caller.
     */
    public Map<String, Object> buildBaseModel() {
        Map<String, Object> model = new HashMap<>();
        model.put("issuer", resolveIssuer());
        model.put("generatedAt", Instant.now());
        return model;
    }

    /**
     * Resolve a Organization ativa e a transforma em {@link IssuerView}.
     * Lança {@link OrganizationNotFoundException} se o contexto não
     * bater com nenhuma org cadastrada (situação anômala que não deveria
     * acontecer em produção).
     *
     * <p>O logo cadastrado é embutido como data URI para dispensar URLs
     * relativas. Para Materiais, o {@link SalesPdfService} aplica o logo
     * da Eletromax diretamente dos recursos do ERP.</p>
     */
    public IssuerView resolveIssuer() {
        Long orgId = OrganizationContext.require();
        Organization org = organizationRepository.findById(orgId)
                .orElseThrow(() -> new OrganizationNotFoundException(orgId));
        OrganizationResponse response = OrganizationMapper.toResponse(org);
        IssuerView base = IssuerView.from(response);
        if (base == null || base.usaEletromax()) return base;
        String dataUri = imageEmbedder.toDataUri(base.logoUrl());
        return new IssuerView(
                base.corporateName(),
                base.tradeName(),
                base.cnpjFormatted(),
                base.stateRegistration(),
                base.municipalRegistration(),
                base.phone(),
                base.email(),
                base.logoUrl(),
                dataUri,
                base.addressLines()
        );
    }
}
