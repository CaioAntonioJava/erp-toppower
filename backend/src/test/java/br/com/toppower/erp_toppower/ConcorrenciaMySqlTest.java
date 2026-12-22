package br.com.toppower.erp_toppower;

import br.com.toppower.erp_toppower.common.context.OrganizationContext;
import br.com.toppower.erp_toppower.payable.dto.PayablePaymentRequest;
import br.com.toppower.erp_toppower.payable.entity.Payable;
import br.com.toppower.erp_toppower.payable.entity.PayableInstallment;
import br.com.toppower.erp_toppower.payable.enums.PayableSource;
import br.com.toppower.erp_toppower.payable.enums.PayableStatus;
import br.com.toppower.erp_toppower.payable.exception.PayableBusinessException;
import br.com.toppower.erp_toppower.payable.repository.PayablePaymentRepository;
import br.com.toppower.erp_toppower.payable.service.PayablePaymentAttachmentService;
import br.com.toppower.erp_toppower.payable.service.PayableService;
import br.com.toppower.erp_toppower.product.entity.Product;
import br.com.toppower.erp_toppower.product.enums.UnitType;
import br.com.toppower.erp_toppower.product.repository.ProductRepository;
import br.com.toppower.erp_toppower.receivable.dto.ReceivablePaymentRequest;
import br.com.toppower.erp_toppower.receivable.entity.Receivable;
import br.com.toppower.erp_toppower.receivable.entity.ReceivableInstallment;
import br.com.toppower.erp_toppower.receivable.enums.ReceivableSource;
import br.com.toppower.erp_toppower.receivable.enums.ReceivableStatus;
import br.com.toppower.erp_toppower.receivable.exception.ReceivableBusinessException;
import br.com.toppower.erp_toppower.receivable.service.ReceivableService;
import br.com.toppower.erp_toppower.sales.salesorder.entity.SalesOrder;
import br.com.toppower.erp_toppower.sales.salesorder.entity.SalesOrderItem;
import br.com.toppower.erp_toppower.sales.salesorder.exception.SalesOrderBusinessException;
import br.com.toppower.erp_toppower.sales.salesorder.service.SalesOrderService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// As transações das duas threads precisam de dados já confirmados em um schema descartável.
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://127.0.0.1:${DB_PORT}/erp_toppower_teste?useSSL=false&allowPublicKeyRetrieval=true",
        "app.bootstrap.enabled=false", "app.cep.import.auto=false", "app.uploads-dir=target/comprovantes-teste"
})
@EnabledIfEnvironmentVariable(named = "DB_NAME", matches = "erp_toppower_teste")
class ConcorrenciaMySqlTest {
    @Autowired EntityManager em;
    @Autowired TransactionTemplate transacao;
    @Autowired PayableService pagar;
    @Autowired PayablePaymentRepository pagamentos;
    @Autowired PayablePaymentAttachmentService anexos;
    @Autowired ReceivableService receber;
    @Autowired SalesOrderService pedidos;
    @Autowired ProductRepository produtos;

    @BeforeEach void iniciar() { OrganizationContext.set(1L); }
    @AfterEach void encerrar() { OrganizationContext.clear(); }

    private int executarEmParalelo(Runnable tarefa) throws Exception {
        var inicio = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        Callable<Integer> executar = () -> {
            iniciar();
            try {
                inicio.await(10, TimeUnit.SECONDS);
                tarefa.run();
                return 1;
            } catch (PayableBusinessException | ReceivableBusinessException | SalesOrderBusinessException esperado) {
                return 0;
            } finally {
                encerrar();
            }
        };
        try {
            var um = pool.submit(executar);
            var dois = pool.submit(executar);
            return um.get(20, TimeUnit.SECONDS) + dois.get(20, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
    }

    private PayableInstallment novaParcela() {
        return transacao.execute(tx -> {
            var conta = new Payable();
            conta.setDescription("Teste de pagamento");
            conta.setIssueDate(LocalDate.now());
            conta.setDueDate(LocalDate.now());
            conta.setValue(BigDecimal.TEN);
            conta.setSupplierId(1L);
            conta.setSourceType(PayableSource.MANUAL);
            em.persist(conta);
            var parcela = new PayableInstallment();
            parcela.setPayableId(conta.getId());
            parcela.setInstallmentNumber(1);
            parcela.setStatus(PayableStatus.ABERTO);
            parcela.setAmount(BigDecimal.TEN);
            parcela.setPaidAmount(BigDecimal.ZERO);
            parcela.setDueDate(LocalDate.now());
            em.persist(parcela);
            return parcela;
        });
    }

    @Test
    void repeticaoParcialNaoDuplicaEEstornoPreservaHistorico() throws Exception {
        var parcela = novaParcela();
        var conta = parcela.getPayableId();
        var pedido = new PayablePaymentRequest(BigDecimal.ONE, LocalDate.now(), null, UUID.randomUUID());
        assertThat(executarEmParalelo(() -> pagar.registerPayment(conta, parcela.getId(), pedido))).isEqualTo(2);
        var outra = new PayablePaymentRequest(BigDecimal.TEN, pedido.paymentDate(), null, pedido.chaveOperacao());
        assertThatThrownBy(() -> pagar.registerPayment(conta, parcela.getId(), outra))
                .isInstanceOf(PayableBusinessException.class);
        var historico = pagar.listPayments(conta);
        assertThat(historico).hasSize(1);
        var id = historico.get(0).getId();
        assertThat(executarEmParalelo(() -> pagar.removePayment(conta, id, "teste", "Duplicado"))).isOne();
        assertThat(pagamentos.sumAmountByPayableId(conta)).isZero();
        var estorno = pagar.getById(conta).payments().get(0);
        assertThat(estorno.estornadoEm()).isNotNull();
        assertThat(estorno.estornadoPor()).isEqualTo("teste");
        assertThat(estorno.motivoEstorno()).isEqualTo("Duplicado");
        assertThat(pagamentos.findByEstornadoEmIsNullAndPaymentDateBetween(LocalDate.now(), LocalDate.now()))
                .noneMatch(p -> p.getId().equals(id));
        assertThat(executarEmParalelo(() -> pagar.settle(conta))).isOne();
        assertThat(pagamentos.sumAmountByPayableId(conta)).isEqualByComparingTo(BigDecimal.TEN);
    }

    @Test
    void comprovantePermaneceNaOrganizacaoAposEstorno() {
        var conta = novaParcela().getPayableId();
        var pdf = new MockMultipartFile("arquivo", "teste.pdf", "application/pdf", "%PDF".getBytes());
        var id = pagar.settle(conta, pdf).payments().get(0).id();
        pagar.removePayment(conta, id, "teste", "Correção");
        assertThat(anexos.loadFile(id).bytes()).isEqualTo("%PDF".getBytes());
        OrganizationContext.set(2L);
        assertThatThrownBy(() -> anexos.loadFile(id)).isInstanceOf(PayableBusinessException.class);
    }

    @Test
    void rollbackDaLiquidacaoRemoveArquivoNovo() {
        var conta = novaParcela().getPayableId();
        var pdf = new MockMultipartFile("arquivo", "teste.pdf", "application/pdf", "%PDF".getBytes());
        var arquivo = transacao.execute(tx -> {
            var id = pagar.settle(conta, pdf).payments().get(0).id();
            var nome = pagamentos.findById(id).orElseThrow().getNomeComprovante();
            var caminho = java.nio.file.Path.of("target/comprovantes-teste/attachments/payments", nome);
            assertThat(caminho).exists();
            tx.setRollbackOnly();
            return caminho;
        });
        assertThat(arquivo).doesNotExist();
        assertThat(pagar.listPayments(conta)).isEmpty();
    }

    @Test
    void duasBaixasNaoExcedemSaldoAReceber() throws Exception {
        var conta = new Receivable();
        var parcela = new ReceivableInstallment();
        transacao.executeWithoutResult(tx -> {
            conta.setDescription("Teste de recebimento");
            conta.setDueDate(LocalDate.now());
            conta.setValue(BigDecimal.TEN);
            conta.setSourceType(ReceivableSource.MANUAL);
            conta.setCustomerId(1L);
            em.persist(conta);
            parcela.setReceivableId(conta.getId());
            parcela.setInstallmentNumber(1);
            parcela.setStatus(ReceivableStatus.ABERTO);
            parcela.setAmount(BigDecimal.TEN);
            parcela.setPaidAmount(BigDecimal.ZERO);
            parcela.setDueDate(LocalDate.now());
            em.persist(parcela);
        });
        var pedido = new ReceivablePaymentRequest(BigDecimal.TEN, LocalDate.now(), null);
        assertThat(executarEmParalelo(() -> receber.registerPayment(conta.getId(), parcela.getId(), pedido))).isOne();
        var lista = receber.listPayments(conta.getId());
        assertThat(lista).hasSize(1);
        var resultado = receber.removePayment(conta.getId(), lista.get(0).getId(), "teste", "Correção");
        assertThat(resultado.paidAmount()).isZero();
        assertThat(resultado.paymentDate()).isNull();
        assertThat(resultado.payments().get(0).estornadoEm()).isNotNull();
    }

    @Test
    void finalizacaoECancelamentoMovimentamEstoqueUmaVez() throws Exception {
        var produto = new Product();
        var pedido = new SalesOrder();
        transacao.executeWithoutResult(tx -> {
            produto.setName("Produto de teste");
            produto.setStockQuantity(BigDecimal.TEN);
            produto.setPrice(BigDecimal.ONE);
            produto.setUnitType(UnitType.UN);
            em.persist(produto);
            pedido.setYear(2026);
            pedido.setSequence(produto.getId());
            pedido.setSellerId(1L);
            pedido.setCustomerId(1L);
            em.persist(pedido);
            var item = new SalesOrderItem();
            item.setSalesOrderId(pedido.getId());
            item.setProductId(produto.getId());
            item.setQuantity(BigDecimal.ONE);
            item.setUnitPrice(BigDecimal.ONE);
            item.setBaseUnitPrice(BigDecimal.ONE);
            item.setTotalPrice(BigDecimal.ONE);
            em.persist(item);
        });
        var conta = receber.generateFromSalesOrder(pedido, BigDecimal.TEN).orElseThrow();
        assertThat(executarEmParalelo(() -> pedidos.advanceStatus(pedido.getId()))).isOne();
        assertThat(produtos.findById(produto.getId()).orElseThrow().getStockQuantity()).isEqualByComparingTo("9");
        assertThat(executarEmParalelo(() -> pedidos.cancel(pedido.getId()))).isOne();
        assertThat(produtos.findById(produto.getId()).orElseThrow().getStockQuantity()).isEqualByComparingTo("10");
        var cancelada = receber.getById(conta.getId());
        assertThat(cancelada.status()).isEqualTo(ReceivableStatus.CANCELADO);
        assertThat(cancelada.installments()).isNotEmpty()
                .allMatch(parcela -> parcela.status() == ReceivableStatus.CANCELADO);
        assertThatThrownBy(() -> receber.activate(conta.getId())).isInstanceOf(ReceivableBusinessException.class);
    }
}
