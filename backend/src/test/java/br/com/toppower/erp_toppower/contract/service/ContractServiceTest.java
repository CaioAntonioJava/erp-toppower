package br.com.toppower.erp_toppower.contract.service;

import br.com.toppower.erp_toppower.company.repository.CompanyRepository;
import br.com.toppower.erp_toppower.contract.dto.ContractCreateRequest;
import br.com.toppower.erp_toppower.contract.dto.ContractUpdateRequest;
import br.com.toppower.erp_toppower.contract.entity.Contract;
import br.com.toppower.erp_toppower.contract.enums.ContractStatus;
import br.com.toppower.erp_toppower.contract.exception.ContractClientNotFoundException;
import br.com.toppower.erp_toppower.contract.repository.ContractClauseRepository;
import br.com.toppower.erp_toppower.contract.repository.ContractRepository;
import br.com.toppower.erp_toppower.contractfinances.service.ContractFinancesService;
import br.com.toppower.erp_toppower.common.context.OrganizationContext;
import br.com.toppower.erp_toppower.customer.repository.CustomerRepository;
import br.com.toppower.erp_toppower.organization.entity.Organization;
import br.com.toppower.erp_toppower.organization.repository.OrganizationRepository;
import br.com.toppower.erp_toppower.receivable.repository.ReceivableRepository;
import br.com.toppower.erp_toppower.receivable.service.ReceivableService;
import br.com.toppower.erp_toppower.servicetemplate.repository.ServiceTemplateRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testes unitários de {@link ContractService} (contratos). Usa Mockito
 * para isolar o service dos repositories e de {@link ContractFinancesService}.
 *
 * <p>Cobre:</p>
 * <ul>
 *   <li>Criação: corrida no gerador de código — violação de unique no
 *       commit ({@code uk_contract_org_code}) dispara nova tentativa com
 *       sequência regenerada, e a exceção é propagada após esgotar as
 *       tentativas;</li>
 *   <li>Atualização: PATCH com cliente inexistente é rejeitado (404) sem
 *       salvar nem sincronizar o controle financeiro.</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class ContractServiceTest {

    @Mock
    private ContractRepository repository;
    @Mock
    private ContractClauseRepository clauseRepository;
    @Mock
    private OrganizationRepository organizationRepository;
    @Mock
    private CustomerRepository customerRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private ServiceTemplateRepository serviceTemplateRepository;
    @Mock
    private ReceivableService receivableService;
    @Mock
    private ReceivableRepository receivableRepository;
    @Mock
    private ContractFinancesService contractFinancesService;
    @Mock
    private PlatformTransactionManager transactionManager;

    private ContractService service;

    @BeforeEach
    void setUp() {
        // TransactionTemplate real sobre um PlatformTransactionManager mockado:
        // executa a callback e "comita" sem tocar em banco (o mock decide
        // quando o commit lança violação de constraint).
        service = new ContractService(repository, clauseRepository, organizationRepository,
                customerRepository, companyRepository, serviceTemplateRepository,
                receivableService, receivableRepository, contractFinancesService,
                new TransactionTemplate(transactionManager));
        // applyNextCode resolve o prefixo da Organization ativa.
        OrganizationContext.set(1L);
        lenient().when(organizationRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(new Organization()));
    }

    @AfterEach
    void tearDown() {
        OrganizationContext.clear();
    }

    private void stubSuccessfulTxManager() {
        when(transactionManager.getTransaction(any()))
                .thenReturn(new SimpleTransactionStatus());
    }

    private Organization organizationWithPrefix(String prefix) {
        Organization org = new Organization();
        org.setContractPrefix(prefix);
        org.setTradeName("Top Power");
        return org;
    }

    private ContractCreateRequest createRequest() {
        return new ContractCreateRequest(
                7L, null, null, null, LocalDate.of(2026, 1, 1),
                new BigDecimal("2300.00"), null, null);
    }

    @Test
    void createRetentaComNovaSequenciaQuandoCodigoColideNoCommit() {
        when(organizationRepository.findById(anyLong()))
                .thenReturn(Optional.of(organizationWithPrefix("CL")));
        when(customerRepository.existsById(7L)).thenReturn(true);
        when(customerRepository.findById(7L)).thenReturn(Optional.empty());
        // 1ª leitura da sequência = 5 (→ código 6, colide); 2ª leitura = 6 (→ código 7).
        when(repository.findMaxSequenceByYearAndOrganizationId(anyInt(), anyLong()))
                .thenReturn(5L, 6L);
        when(repository.save(any(Contract.class))).thenAnswer(inv -> inv.getArgument(0));
        // Em produção a inserção só faz flush no commit do save — a violação
        // de unique aparece no commit da 1ª tentativa e não na 2ª.
        doThrow(new DataIntegrityViolationException("uk_contract_org_code"))
                .doNothing()
                .when(transactionManager).commit(any(TransactionStatus.class));
        stubSuccessfulTxManager();
        // O save mockado não atribui id — as consultas de cláusulas chegam
        // com contractId null; use any() (casa com null).
        when(clauseRepository.findByContractIdOrderByClauseNumberAsc(any()))
                .thenReturn(List.of());

        var response = service.create(createRequest());

        assertEquals("CL-007-" + LocalDate.now().getYear(), response.code());
        ArgumentCaptor<Contract> saved = ArgumentCaptor.forClass(Contract.class);
        verify(repository, times(2)).save(saved.capture());
        assertEquals(6L, saved.getAllValues().get(0).getSequence());
        assertEquals(7L, saved.getAllValues().get(1).getSequence());
        verify(contractFinancesService, times(2)).createControlForContract(any(Contract.class));
    }

    @Test
    void createPropagaViolacaoAposEsgotarTentativas() {
        when(organizationRepository.findById(anyLong()))
                .thenReturn(Optional.of(organizationWithPrefix("CL")));
        when(customerRepository.existsById(7L)).thenReturn(true);
        when(customerRepository.findById(7L)).thenReturn(Optional.empty());
        when(repository.findMaxSequenceByYearAndOrganizationId(anyInt(), anyLong()))
                .thenReturn(0L);
        when(repository.save(any(Contract.class))).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new DataIntegrityViolationException("uk_contract_org_code"))
                .when(transactionManager).commit(any(TransactionStatus.class));
        stubSuccessfulTxManager();
        // O save mockado não atribui id — as consultas de cláusulas chegam
        // com contractId null; use any() (casa com null).
        when(clauseRepository.findByContractIdOrderByClauseNumberAsc(any()))
                .thenReturn(List.of());

        assertThrows(DataIntegrityViolationException.class, () -> service.create(createRequest()));

        verify(repository, times(3)).save(any(Contract.class));
    }

    @Test
    void updateRejeitaClienteInexistenteSemSalvar() {
        Contract contract = new Contract();
        contract.setId(1L);
        contract.setStatus(ContractStatus.ATIVO);
        contract.setCustomerId(9L);
        when(repository.findById(1L)).thenReturn(Optional.of(contract));
        when(customerRepository.existsById(999L)).thenReturn(false);

        var request = new ContractUpdateRequest(999L, null, null, null, null, null,
                new BigDecimal("2300.00"), null, null);

        assertThrows(ContractClientNotFoundException.class,
                () -> service.update(1L, request));
        verify(repository, never()).save(any(Contract.class));
        verify(contractFinancesService, never()).syncControlWithContract(any(Contract.class));
        verify(clauseRepository, never()).deleteByContractId(eq(1L));
    }
}
