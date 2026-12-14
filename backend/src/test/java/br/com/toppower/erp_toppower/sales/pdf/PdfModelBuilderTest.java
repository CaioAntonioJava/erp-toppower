package br.com.toppower.erp_toppower.sales.pdf;

import br.com.toppower.erp_toppower.common.context.OrganizationContext;
import br.com.toppower.erp_toppower.organization.entity.Organization;
import br.com.toppower.erp_toppower.organization.repository.OrganizationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PdfModelBuilderTest {

    @AfterEach
    void limparOrganizacao() {
        OrganizationContext.clear();
    }

    @ParameterizedTest
    @ValueSource(strings = {"59.530.698/0001-08", "59530698000108"})
    void usaApenasOCnpjDoEmissorAoAlternarOrganizacoes(String cnpjMateriais) {
        var repositorio = mock(OrganizationRepository.class);
        var imagens = mock(ImageEmbedder.class);
        var modelos = new PdfModelBuilder(repositorio, imagens);
        when(repositorio.findById(10L)).thenReturn(organizacao(cnpjMateriais, "/logos/anterior.png"));
        when(repositorio.findById(20L)).thenReturn(organizacao("13.433.616/0001-06", "/logos/engenharia.png"));
        when(repositorio.findById(30L)).thenReturn(organizacao("59.530.698/0002-99", "/logos/filial.png"));
        when(imagens.toDataUri("/logos/engenharia.png")).thenReturn("logo da engenharia");

        OrganizationContext.set(10L);
        assertTrue(modelos.resolveIssuer().usaEletromax());
        verify(imagens, never()).toDataUri("/logos/anterior.png");

        OrganizationContext.set(20L);
        var engenharia = modelos.resolveIssuer();
        assertFalse(engenharia.usaEletromax());
        assertEquals("logo da engenharia", engenharia.logoDataUri());

        OrganizationContext.set(30L);
        assertFalse(modelos.resolveIssuer().usaEletromax());
        verify(imagens).toDataUri("/logos/filial.png");
    }

    private Optional<Organization> organizacao(String cnpj, String logo) {
        var org = new Organization();
        // O mesmo nome fantasia não deve ativar a marca em outro CNPJ.
        org.setTradeName("TOP POWER MATERIAIS");
        org.setCnpj(cnpj);
        org.setLogoUrl(logo);
        return Optional.of(org);
    }
}
