package br.com.toppower.erp_toppower;

import br.com.toppower.erp_toppower.boleto.entity.Boleto;
import br.com.toppower.erp_toppower.boleto.exception.BoletoNotFoundException;
import br.com.toppower.erp_toppower.boleto.repository.BoletoRepository;
import br.com.toppower.erp_toppower.boleto.service.BoletoService;
import br.com.toppower.erp_toppower.common.context.OrganizationContext;
import br.com.toppower.erp_toppower.common.enums.RegistrationStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class ErpToppowerApplicationTests {
    @Autowired
    private EntityManager entityManager;

    @Autowired
    private BoletoRepository boletoRepository;

    @Autowired
    private BoletoService boletoService;

    @Test
    @Transactional
    void restringeLeituraEAlteracaoPorIdAOrganizacaoAtiva() {
        Boleto boleto = new Boleto();
        boleto.setOrganizationId(1L);
        boleto.setValue(BigDecimal.TEN);
        boleto.setDueDate(LocalDate.of(2026, 12, 10));
        boleto.setStatus(RegistrationStatus.ATIVO);
        entityManager.persist(boleto);
        entityManager.flush();
        entityManager.clear();

        try {
            OrganizationContext.set(2L);
            assertTrue(boletoRepository.findById(boleto.getId()).isEmpty());
            assertThrows(BoletoNotFoundException.class, () -> boletoService.softDelete(boleto.getId()));

            OrganizationContext.set(1L);
            assertEquals(RegistrationStatus.ATIVO, boletoRepository.findById(boleto.getId()).orElseThrow().getStatus());
        } finally {
            OrganizationContext.clear();
        }
    }


	@Test
	void contextLoads() {
	}

}
