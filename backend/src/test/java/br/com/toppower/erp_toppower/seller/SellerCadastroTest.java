package br.com.toppower.erp_toppower.seller;

import br.com.toppower.erp_toppower.common.context.OrganizationContext;
import br.com.toppower.erp_toppower.seller.dto.SellerCreateRequest;
import br.com.toppower.erp_toppower.seller.dto.SellerUpdateRequest;
import br.com.toppower.erp_toppower.seller.enums.SellerStatus;
import br.com.toppower.erp_toppower.seller.service.SellerService;
import jakarta.persistence.EntityManager;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class SellerCadastroTest {

    @Test
    @Transactional
    void aceitaVariosVendedoresSoComNomeNaMesmaEmpresa(
            @Autowired SellerService vendedores, @Autowired EntityManager entidades, @Autowired Validator validador) {
        OrganizationContext.set(1L);
        try {
            var primeiro = new SellerCreateRequest("Ana Silva", null, null, null, null, null);
            var segundo = new SellerCreateRequest("Carlos Lima", " ", "", "  ", null, null);
            assertThat(validador.validate(primeiro)).isEmpty();
            assertThat(validador.validate(segundo)).isEmpty();

            var ana = vendedores.create(primeiro);
            var carlos = vendedores.create(segundo);
            entidades.flush();
            entidades.clear();

            assertThat(ana.id()).isNotEqualTo(carlos.id());
            var salvo = vendedores.getById(carlos.id());
            assertThat(salvo.status()).isEqualTo(SellerStatus.ATIVO);
            assertThat(salvo.cpf()).isNull();
            assertThat(salvo.email()).isNull();
            assertThat(salvo.phone()).isNull();
            assertThat(salvo.commissionRate()).isNull();
        } finally {
            OrganizationContext.clear();
        }
    }

    @Test
    void exigeNomeEValidaCamposPreenchidos(@Autowired Validator validador) {
        var dados = new SellerCreateRequest("  ", "invalido", null, "11111111111", null, null);
        assertThat(validador.validate(dados))
                .extracting(erro -> erro.getPropertyPath().toString())
                .containsExactlyInAnyOrder("name", "email", "cpf");

        var semNome = new SellerUpdateRequest("  ", null, null, null, null, null);
        assertThat(validador.validate(semNome)).isNotEmpty();
    }
}
