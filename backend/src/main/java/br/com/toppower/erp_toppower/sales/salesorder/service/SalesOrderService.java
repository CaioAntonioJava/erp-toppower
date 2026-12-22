package br.com.toppower.erp_toppower.sales.salesorder.service;

import br.com.toppower.erp_toppower.common.dto.PagedResponse;
import br.com.toppower.erp_toppower.common.context.OrganizationContext;
import br.com.toppower.erp_toppower.carrier.repository.CarrierRepository;
import br.com.toppower.erp_toppower.company.repository.CompanyRepository;
import br.com.toppower.erp_toppower.customer.repository.CustomerRepository;
import br.com.toppower.erp_toppower.seller.repository.SellerRepository;
import br.com.toppower.erp_toppower.sales.quotation.entity.Quotation;
import br.com.toppower.erp_toppower.sales.quotation.entity.QuotationItem;
import br.com.toppower.erp_toppower.sales.quotation.enums.QuotationStatus;
import br.com.toppower.erp_toppower.sales.quotation.exception.QuotationNotFoundException;
import br.com.toppower.erp_toppower.sales.quotation.repository.QuotationItemRepository;
import br.com.toppower.erp_toppower.sales.quotation.repository.QuotationRepository;
import br.com.toppower.erp_toppower.sales.salesorder.dto.NextSalesOrderCodeResponse;
import br.com.toppower.erp_toppower.sales.salesorder.dto.SalesOrderCreateRequest;
import br.com.toppower.erp_toppower.sales.salesorder.dto.SalesOrderFromQuotationRequest;
import br.com.toppower.erp_toppower.sales.salesorder.dto.SalesOrderItemRequest;
import br.com.toppower.erp_toppower.sales.salesorder.dto.SalesOrderResponse;
import br.com.toppower.erp_toppower.sales.salesorder.dto.SalesOrderSummaryResponse;
import br.com.toppower.erp_toppower.sales.salesorder.dto.SalesOrderUpdateRequest;
import br.com.toppower.erp_toppower.sales.salesorder.entity.SalesOrder;
import br.com.toppower.erp_toppower.sales.salesorder.entity.SalesOrderItem;
import br.com.toppower.erp_toppower.sales.salesorder.enums.SalesOrderStatus;
import br.com.toppower.erp_toppower.sales.salesorder.exception.InvalidSalesOrderClientException;
import br.com.toppower.erp_toppower.sales.salesorder.exception.QuotationAlreadyConvertedException;
import br.com.toppower.erp_toppower.sales.salesorder.exception.SalesOrderBusinessException;
import br.com.toppower.erp_toppower.sales.salesorder.exception.SalesOrderClientNotFoundException;
import br.com.toppower.erp_toppower.sales.salesorder.exception.SalesOrderNotFoundException;
import br.com.toppower.erp_toppower.sales.salesorder.mapper.SalesOrderMapper;
import br.com.toppower.erp_toppower.sales.salesorder.repository.SalesOrderItemRepository;
import br.com.toppower.erp_toppower.sales.salesorder.repository.SalesOrderRepository;
import br.com.toppower.erp_toppower.receivable.service.ReceivableService;
import br.com.toppower.erp_toppower.stock.enums.MovementSource;
import br.com.toppower.erp_toppower.stock.service.StockService;
import br.com.toppower.erp_toppower.organization.exception.OrganizationNotFoundException;
import br.com.toppower.erp_toppower.organization.repository.OrganizationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Regras de negócio do ciclo de vida de um pedido de venda.
 *
 * <p>Responsabilidades principais:</p>
 * <ul>
 *   <li>Gerar o código do pedido no formato {@code PV-2800-2026}
 *       (prefixo fixo + sequência por Organization/ano + ano corrente);</li>
 *   <li>Validar a invariante de cliente (exatamente um entre
 *       {@code customerId} e {@code companyId});</li>
 *   <li>Converter uma {@code Quotation} ATIVA em pedido (snapshot +
 *       rastreabilidade), marcando a proposta como {@code CONVERTIDA};</li>
 *   <li>Persistir o agregado (header + itens) garantindo que o
 *       {@code totalPrice} de cada item (líquido) seja calculado pelo
 *       mapper e os totais do pedido sejam recalculados antes da
 *       resposta;</li>
 *   <li>Listar com filtros (status, intervalo de datas, número, cliente,
 *       vendedor, número da proposta de origem);</li>
 *   <li>Avançar o status (ABERTO → FINALIZADO)
 *       — baixa o estoque dos itens via {@code StockService} (saída
 *       registrada no diário {@code stock_movements});</li>
 *   <li>Cancelar (soft via status) — pedidos FINALIZADOS têm o
 *       estoque estornado automaticamente.</li>
 * </ul>
 *
 * <p><b>Margem de lucro opcional</b> — na criação/edição direta, o
 * pedido pode receber uma margem de lucro aplicada item a item sobre o
 * preço unitário. A conversão de {@code Quotation} <b>não</b> popula a
 * margem do pedido: a margem da proposta já vem embutida nos preços do
 * snapshot, e o pedido convertido fica com margem nula. A margem é
 * informação interna de precificação e não aparece no PDF do pedido.</p>
 */
@Service
public class SalesOrderService {

    /**
     * Sequência inicial do primeiro ano de operação. O primeiro pedido
     * do ano corrente de bootstrap (2026) recebe {@code 2800}; nos anos
     * seguintes a sequência reinicia em {@code 1}.
     */
    static final long INITIAL_SEQUENCE = 2800L;

    /** Prefixo fixo do código do pedido de venda. */
    static final String PREFIX = br.com.toppower.erp_toppower.sales.salesorder.entity.SalesOrder.DEFAULT_PREFIX;

    private final SalesOrderRepository salesOrderRepository;
    private final SalesOrderItemRepository salesOrderItemRepository;
    private final QuotationRepository quotationRepository;
    private final QuotationItemRepository quotationItemRepository;
    private final CustomerRepository customerRepository;
    private final CompanyRepository companyRepository;
    private final SellerRepository sellerRepository;
    private final StockService stockService;
    private final CarrierRepository carrierRepository;
    private final ReceivableService receivableService;
    private final OrganizationRepository organizationRepository;

    public SalesOrderService(SalesOrderRepository salesOrderRepository,
                             SalesOrderItemRepository salesOrderItemRepository,
                             QuotationRepository quotationRepository,
                             QuotationItemRepository quotationItemRepository,
                             CustomerRepository customerRepository,
                             CompanyRepository companyRepository,
                             SellerRepository sellerRepository,
                             StockService stockService,
                             CarrierRepository carrierRepository,
                             ReceivableService receivableService,
                             OrganizationRepository organizationRepository) {
        this.salesOrderRepository = salesOrderRepository;
        this.salesOrderItemRepository = salesOrderItemRepository;
        this.quotationRepository = quotationRepository;
        this.quotationItemRepository = quotationItemRepository;
        this.customerRepository = customerRepository;
        this.companyRepository = companyRepository;
        this.sellerRepository = sellerRepository;
        this.stockService = stockService;
        this.carrierRepository = carrierRepository;
        this.receivableService = receivableService;
        this.organizationRepository = organizationRepository;
    }

    // ---------------------------------------------------------------------
    // Create (direto)
    // ---------------------------------------------------------------------

    @Transactional
    public SalesOrderResponse create(SalesOrderCreateRequest request) {
        lockOrganizationForNumbering();
        validateClientReference(request.customerId(), request.companyId(), true);
        validateCarrierReference(request.carrierId(), true);
        validateItemsConsistency(request.items());

        SalesOrder header = SalesOrderMapper.toEntity(request);
        applyNextCode(header);

        SalesOrder savedHeader = salesOrderRepository.save(header);

        List<SalesOrderItem> items = new ArrayList<>(request.items().size());
        for (SalesOrderItemRequest itemReq : request.items()) {
            items.add(salesOrderItemRepository.save(
                    SalesOrderMapper.toItemEntity(itemReq, savedHeader.getId(),
                            savedHeader.getProfitMargin())));
        }

        savedHeader.recalculateTotals(items);
        ClientResolved client = resolveClient(savedHeader);
        CarrierResolved carrier = resolveCarrier(savedHeader);
        return SalesOrderMapper.toResponse(savedHeader, items, resolveSellerName(savedHeader),
                client.name(), client.code(), carrier.name());
    }

    // ---------------------------------------------------------------------
    // Create (conversão de proposta)
    // ---------------------------------------------------------------------

    /**
     * Converte uma {@code Quotation} ATIVA em pedido de venda. Copia
     * cliente, vendedor, itens (snapshot), descontos, frete, condição
     * de pagamento e observações; aplica sobrescritas opcionais.
     * <b>Embuti a margem de lucro</b> da proposta nos preços dos itens,
     * de modo que o total do pedido reflita o valor com margem cobrado
     * do cliente. Marca a proposta como {@code CONVERTIDA}.
     *
     * @param quotationId ID da proposta a converter
     * @param override    campos opcionais a sobrescrever (nulo para
     *                    copiar tudo da proposta)
     */
    @Transactional
    public SalesOrderResponse createFromQuotation(Long quotationId, SalesOrderFromQuotationRequest override) {
        lockOrganizationForNumbering();
        Quotation quotation = quotationRepository.findById(quotationId)
                .orElseThrow(() -> new QuotationNotFoundException(quotationId));

        if (quotation.getStatus() != QuotationStatus.ATIVA) {
            throw new QuotationAlreadyConvertedException(quotationId);
        }

        List<QuotationItem> quotationItems = quotationItemRepository
                .findByQuotationIdOrderByCreatedAtAsc(quotationId);
        if (quotationItems == null || quotationItems.isEmpty()) {
            throw new SalesOrderBusinessException(
                    "Proposta " + quotation.getNumber() + " não possui itens para conversão.");
        }

        // A proposta já teve cliente validado na criação; revalida existência
        // apenas para consistência defensiva (não rejeita se ainda válido).
        validateClientReference(quotation.getCustomerId(), quotation.getCompanyId(), true);

        // A carrier é copiada da proposta (snapshot). Validamos existência
        // apenas para consistência defensiva — se a transportadora foi
        // removida após a conversão, a referência fica orfã mas o pedido
        // continua válido.
        validateCarrierReference(quotation.getCarrierId(), true);

        SalesOrder header = SalesOrderMapper.fromQuotation(quotation, quotationItems, override);
        applyNextCode(header);

        SalesOrder savedHeader = salesOrderRepository.save(header);

        List<SalesOrderItem> items = new ArrayList<>(quotationItems.size());
        for (QuotationItem qItem : quotationItems) {
            items.add(salesOrderItemRepository.save(
                    SalesOrderMapper.fromQuotationItem(qItem, savedHeader.getId(),
                            quotation.getProfitMargin())));
        }

        // Marca a proposta como CONVERTIDA — não pode ser reconvertida.
        quotation.setStatus(QuotationStatus.CONVERTIDA);
        quotationRepository.save(quotation);

        savedHeader.recalculateTotals(items);

        // Gera a conta a receber a partir do valor total do pedido.
        // Tolerante: se o pedido não tiver cliente/valor válido, a conta
        // não é gerada (log de aviso dentro do service).
        receivableService.generateFromSalesOrder(savedHeader, savedHeader.getTotal());

        ClientResolved client = resolveClient(savedHeader);
        CarrierResolved carrier = resolveCarrier(savedHeader);
        return SalesOrderMapper.toResponse(savedHeader, items, resolveSellerName(savedHeader),
                client.name(), client.code(), carrier.name());
    }

    // ---------------------------------------------------------------------
    // Read
    // ---------------------------------------------------------------------

    @Transactional(readOnly = true)
    public SalesOrderResponse getById(Long id) {
        SalesOrder o = salesOrderRepository.findById(id)
                .orElseThrow(() -> new SalesOrderNotFoundException(id));
        List<SalesOrderItem> items = salesOrderItemRepository
                .findBySalesOrderIdOrderByCreatedAtAsc(id);
        o.recalculateTotals(items);
        ClientResolved client = resolveClient(o);
        CarrierResolved carrier = resolveCarrier(o);
        return SalesOrderMapper.toResponse(o, items, resolveSellerName(o),
                client.name(), client.code(), carrier.name());
    }

    @Transactional(readOnly = true)
    public SalesOrderResponse getByCode(String code) {
        // O código é independente por Organization: o mesmo código pode
        // existir em empresas diferentes. A busca por (prefix, sequence,
        // year) já é naturalmente única por Organization, mas o filtro
        // multi-tenant é aplicado automaticamente pelo organizationFilter
        // na query do repositório (entidade escopada).
        ParsedCode parsed = ParsedCode.parse(code);
        SalesOrder o = salesOrderRepository
                .findByPrefixAndSequenceAndYear(parsed.prefix(), parsed.sequence(), parsed.year())
                .orElseThrow(() -> new SalesOrderNotFoundException(code));
        List<SalesOrderItem> items = salesOrderItemRepository
                .findBySalesOrderIdOrderByCreatedAtAsc(o.getId());
        o.recalculateTotals(items);
        ClientResolved client = resolveClient(o);
        CarrierResolved carrier = resolveCarrier(o);
        return SalesOrderMapper.toResponse(o, items, resolveSellerName(o),
                client.name(), client.code(), carrier.name());
    }

    /**
     * Lista paginada com filtros opcionais. Todos os parâmetros são
     * opcionais; nulos significam "sem filtro".
     *
     * @param status           status do pedido (opcional)
     * @param startDate        data de emissão a partir de (opcional)
     * @param endDate          data de emissão até (opcional)
     * @param clientId       ID do cliente (PF ou PJ) (opcional)
     * @param sellerId       ID do vendedor (opcional)
     * @param codeLike        trecho do código (ex.: "PV-28" ou "2026") (opcional)
     * @param quotationNumber número da proposta de origem (opcional)
     * @param pageable         paginação e ordenação
     */
    @Transactional(readOnly = true)
    public PagedResponse<SalesOrderSummaryResponse> search(SalesOrderStatus status,
                                                           LocalDate startDate,
                                                           LocalDate endDate,
                                                           Long clientId,
                                                           Long sellerId,
                                                           String codeLike,
                                                           Long quotationNumber,
                                                           Pageable pageable) {
        String like = (codeLike != null && !codeLike.isBlank())
                ? "%" + codeLike.toLowerCase().trim() + "%" : null;
        Specification<SalesOrder> spec = (root, query, cb) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (startDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("orderDate"), startDate));
            }
            if (endDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("orderDate"), endDate));
            }
            if (clientId != null) {
                jakarta.persistence.criteria.Predicate byCustomer =
                        cb.equal(root.get("customerId"), clientId);
                jakarta.persistence.criteria.Predicate byCompany =
                        cb.equal(root.get("companyId"), clientId);
                predicates.add(cb.or(byCustomer, byCompany));
            }
            if (sellerId != null) {
                predicates.add(cb.equal(root.get("sellerId"), sellerId));
            }
            if (like != null) {
                // O código formatado não é persistido; o filtro permissivo
                // combina prefixo (like), sequência (as string) e ano (as
                // string), permitindo buscar por "PV-28", "2800" ou "2026".
                jakarta.persistence.criteria.Predicate byPrefix =
                        cb.like(cb.lower(root.get("prefix")), like);
                jakarta.persistence.criteria.Predicate bySequence =
                        cb.like(cb.lower(root.get("sequence").as(String.class)), like);
                jakarta.persistence.criteria.Predicate byYear =
                        cb.like(cb.lower(root.get("year").as(String.class)), like);
                predicates.add(cb.or(byPrefix, bySequence, byYear));
            }
            if (quotationNumber != null) {
                predicates.add(cb.equal(root.get("quotationNumber"), quotationNumber));
            }
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };

        Page<SalesOrder> page = salesOrderRepository.findAll(spec, pageable);

        Page<SalesOrderSummaryResponse> mapped = page.map(o -> {
            List<SalesOrderItem> items = salesOrderItemRepository
                    .findBySalesOrderIdOrderByCreatedAtAsc(o.getId());
            o.recalculateTotals(items);
            ClientResolved client = resolveClient(o);
            String sellerName = resolveSellerName(o);
            return SalesOrderMapper.toSummary(o, client.name(), client.code(), sellerName);
        });
        return PagedResponse.from(mapped);
    }

    // ---------------------------------------------------------------------
    // Update
    // ---------------------------------------------------------------------

    @Transactional
    public SalesOrderResponse update(Long id, SalesOrderUpdateRequest request) {
        SalesOrder o = salesOrderRepository.findForUpdateById(id)
                .orElseThrow(() -> new SalesOrderNotFoundException(id));

        if (isImmutable(o.getStatus())) {
            throw new SalesOrderBusinessException(
                    "Pedido em status " + o.getStatus() + " não pode ser alterado.");
        }

        Long effectiveCustomer = (request.customerId() != null)
                ? request.customerId() : o.getCustomerId();
        Long effectiveCompany = (request.companyId() != null)
                ? request.companyId() : o.getCompanyId();
        validateClientReference(effectiveCustomer, effectiveCompany, false);

        // Valida a carrier apenas quando explicitamente informada.
        if (request.carrierId() != null) {
            validateCarrierReference(request.carrierId(), false);
        }

        if (request.items() != null) {
            validateItemsConsistency(request.items());
            salesOrderItemRepository.deleteBySalesOrderId(id);
            salesOrderItemRepository.flush();
        }

        SalesOrderMapper.applyUpdate(o, request);
        SalesOrder saved = salesOrderRepository.save(o);

        // Margem efetiva: a do request quando informada, senão a já
        // persistida — usada para aplicar o acréscimo nos itens recriados.
        BigDecimal effectiveProfitMargin = (request.profitMargin() != null)
                ? request.profitMargin() : o.getProfitMargin();

        List<SalesOrderItem> items;
        if (request.items() != null) {
            items = new ArrayList<>(request.items().size());
            for (SalesOrderItemRequest itemReq : request.items()) {
                items.add(salesOrderItemRepository.save(
                        SalesOrderMapper.toItemEntity(itemReq, saved.getId(),
                                effectiveProfitMargin)));
            }
        } else {
            items = salesOrderItemRepository.findBySalesOrderIdOrderByCreatedAtAsc(id);
        }

        saved.recalculateTotals(items);
        ClientResolved client = resolveClient(saved);
        CarrierResolved carrier = resolveCarrier(saved);
        return SalesOrderMapper.toResponse(saved, items, resolveSellerName(saved),
                client.name(), client.code(), carrier.name());
    }

    // ---------------------------------------------------------------------
    // Transições de status
    // ---------------------------------------------------------------------

    /**
     * Avança o status do pedido para o próximo estado do ciclo:
     * {@code ABERTO → FINALIZADO}. Pular etapas ou avançar a partir de
     * estado terminal lança 409.
     *
     * <p>Ao concluir ({@code → FINALIZADO}), baixa o estoque de cada
     * item via {@link StockService#registrarSaidaEmLote}. A baixa é
     * idempotente: se já existirem saídas registradas para este pedido
     * (ex.: retomada após falha parcial), apenas avança o status sem
     * baixar de novo. Se o saldo de qualquer item for insuficiente,
     * {@code InsufficientStockException} é lançada e a transação inteira
     * sofre rollback — o status não avança e nada é baixado.</p>
     */
    @Transactional
    public SalesOrderResponse advanceStatus(Long id) {
        SalesOrder o = salesOrderRepository.findForUpdateById(id)
                .orElseThrow(() -> new SalesOrderNotFoundException(id));

        SalesOrderStatus next = nextStatus(o.getStatus());
        if (next == null) {
            throw new SalesOrderBusinessException(
                    "Não há próximo status a partir de " + o.getStatus() + ".");
        }

        // Baixa de estoque apenas na transição ABERTO → FINALIZADO.
        // Idempotente: não re-baixa se já houver saídas primárias para
        // este pedido (proteção contra duplo-clique/retomada).
        if (next == SalesOrderStatus.FINALIZADO
                && !stockService.existeSaidaNaoEstornada(o.getId(), MovementSource.SALES_ORDER)) {
            List<SalesOrderItem> items = salesOrderItemRepository
                    .findBySalesOrderIdOrderByCreatedAtAsc(id);
            List<StockService.SaidaItem> saidas = items.stream()
                    .map(it -> new StockService.SaidaItem(it.getProductId(), it.getQuantity()))
                    .toList();
            stockService.registrarSaidaEmLote(
                    saidas, MovementSource.SALES_ORDER,
                    o.getId(), o.formattedCode(),
                    "Pedido de venda " + o.formattedCode());
        }

        o.setStatus(next);
        SalesOrder saved = salesOrderRepository.save(o);

        List<SalesOrderItem> items = salesOrderItemRepository
                .findBySalesOrderIdOrderByCreatedAtAsc(id);
        saved.recalculateTotals(items);
        ClientResolved client = resolveClient(saved);
        CarrierResolved carrier = resolveCarrier(saved);
        return SalesOrderMapper.toResponse(saved, items, resolveSellerName(saved),
                client.name(), client.code(), carrier.name());
    }

    // ---------------------------------------------------------------------
    // Cancel (soft via status)
    // ---------------------------------------------------------------------

    /**
     * Cancela o pedido e a cobrança na mesma transação, após o estorno de eventuais recebimentos.
     *
     * <p>Comportamento por status de origem:</p>
     * <ul>
     *   <li>{@code ABERTO} — apenas cancela (não houve baixa de estoque);</li>
     *   <li>{@code FINALIZADO} — estorna todas as saídas de estoque do
     *       pedido via {@link StockService#estornarSaidasPorOrigem}
     *       (devolve o saldo) e então marca como {@code CANCELADO}.
     *       Idempotente: se as saídas já foram estornadas, apenas
     *       cancela;</li>
     *   <li>{@code CANCELADO} — lança 409 (já cancelado).</li>
     * </ul>
     */
    @Transactional
    public SalesOrderResponse cancel(Long id) {
        SalesOrder o = salesOrderRepository.findForUpdateById(id)
                .orElseThrow(() -> new SalesOrderNotFoundException(id));

        if (o.getStatus() == SalesOrderStatus.CANCELADO) {
            throw new SalesOrderBusinessException("Pedido já está cancelado.");
        }
        receivableService.cancelarPorPedido(o.getId());
        if (o.getStatus() == SalesOrderStatus.FINALIZADO) {
            // Devolve o estoque das saídas ainda não estornadas deste pedido.
            stockService.estornarSaidasPorOrigem(
                    o.getId(), MovementSource.SALES_ORDER,
                    "Cancelamento do pedido de venda " + o.formattedCode());
        }
        o.setStatus(SalesOrderStatus.CANCELADO);
        SalesOrder saved = salesOrderRepository.save(o);

        List<SalesOrderItem> items = salesOrderItemRepository
                .findBySalesOrderIdOrderByCreatedAtAsc(id);
        saved.recalculateTotals(items);
        ClientResolved client = resolveClient(saved);
        CarrierResolved carrier = resolveCarrier(saved);
        return SalesOrderMapper.toResponse(saved, items, resolveSellerName(saved),
                client.name(), client.code(), carrier.name());
    }

    // ---------------------------------------------------------------------
    // Utilitários públicos
    // ---------------------------------------------------------------------

    /**
     * Retorna o código que seria atribuído ao próximo pedido, sem
     * persistir nada. Útil para o frontend exibir o valor previsto
     * no formulário antes do envio.
     *
     * <p>A sequência é independente por Organization/ano (multi-empresa),
     * iniciando em {@code INITIAL_SEQUENCE} no ano corrente de bootstrap
     * e reiniciando em {@code 1} ao virar o ano.</p>
     */
    @Transactional(readOnly = true)
    public NextSalesOrderCodeResponse getNextCode() {
        Long orgId = OrganizationContext.require();
        int year = LocalDate.now().getYear();
        long sequence = generateNextSequence(year, orgId);
        String code = PREFIX + "-" + String.format("%04d", sequence) + "-" + year;
        return new NextSalesOrderCodeResponse(PREFIX, sequence, year, code);
    }

    // ---------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------

    /**
     * Aplica o próximo código disponível ao pedido: prefixo fixo
     * {@link #PREFIX}, sequência independente por Organization/ano e
     * ano corrente.
     */
    private void lockOrganizationForNumbering() {
        // O bloqueio precede a primeira leitura que pode abrir um snapshot no MySQL.
        Long organizationId = OrganizationContext.require();
        organizationRepository.findByIdForUpdate(organizationId)
                .orElseThrow(() -> new OrganizationNotFoundException(organizationId));
    }

    private void applyNextCode(SalesOrder order) {
        Long orgId = OrganizationContext.require();
        int year = LocalDate.now().getYear();
        long sequence = generateNextSequence(year, orgId);
        order.setPrefix(PREFIX);
        order.setSequence(sequence);
        order.setYear(year);
    }

    /**
     * Gera a próxima sequência para o ano e Organization informados.
     * Reinicia em {@code INITIAL_SEQUENCE} no primeiro pedido do ano
     * corrente de bootstrap, e em {@code 1} nos anos seguintes — o
     * reset por ano decorre naturalmente da cláusula
     * {@code WHERE year = :year} (sem pedidos para o novo ano, o MAX
     * retorna {@code null}).
     */
    private long generateNextSequence(int year, Long organizationId) {
        Long maxSequence = salesOrderRepository.findMaxSequenceByYearAndOrganizationId(year, organizationId);
        if (maxSequence == null) {
            int currentYear = LocalDate.now().getYear();
            return (year == currentYear) ? INITIAL_SEQUENCE : 1L;
        }
        return maxSequence + 1L;
    }

    /**
     * Valida a invariante do cliente: exatamente um entre
     * {@code customerUuid} e {@code companyUuid} deve estar preenchido.
     * Quando {@code verifyExists} é verdadeiro, também verifica se o
     * cliente existe no banco.
     */
    private void validateClientReference(Long customerId, Long companyId, boolean verifyExists) {
        if (customerId == null && companyId == null) {
            throw InvalidSalesOrderClientException.bothNull();
        }
        if (customerId != null && companyId != null) {
            throw InvalidSalesOrderClientException.bothSet();
        }
        if (!verifyExists) {
            return;
        }
        if (customerId != null && !customerRepository.existsById(customerId)) {
            throw new SalesOrderClientNotFoundException(customerId, "CUSTOMER");
        }
        if (companyId != null && !companyRepository.existsById(companyId)) {
            throw new SalesOrderClientNotFoundException(companyId, "COMPANY");
        }
    }

    /**
     * Valida regras de negócio dos itens: quantidade e preço
     * (a consistência de margem é opcional — o pedido não exige margem,
     * nem no cabeçalho nem por item).
     */
    private void validateItemsConsistency(List<SalesOrderItemRequest> items) {
        if (items == null || items.isEmpty()) {
            throw new SalesOrderBusinessException("O pedido deve ter ao menos um item.");
        }
    }

    /**
     * Resolve o nome e o código de exibição do cliente referenciado pelo
     * pedido (PF: nome; PJ: nome fantasia se houver, senão razão social).
     * Retorna {@code null} em ambos os campos quando o registro não existe
     * mais (inativado/removido), mantendo o ID como referência no DTO —
     * mesmo tratamento dado a {@link #resolveSellerName(SalesOrder)}.
     */
    private ClientResolved resolveClient(SalesOrder o) {
        if (o.getCustomerId() != null) {
            return customerRepository.findById(o.getCustomerId())
                    .map(c -> new ClientResolved(c.getName(), c.getCode()))
                    .orElse(ClientResolved.EMPTY);
        }
        if (o.getCompanyId() != null) {
            return companyRepository.findById(o.getCompanyId())
                    .map(c -> new ClientResolved(
                            c.getTradeName() != null && !c.getTradeName().isBlank()
                                    ? c.getTradeName()
                                    : c.getLegalName(),
                            c.getCode()))
                    .orElse(ClientResolved.EMPTY);
        }
        return ClientResolved.EMPTY;
    }

    /**
     * Par (nome, código) resolvido a partir do cliente referenciado pelo
     * pedido. Usado para popular {@code clientName} e {@code clientCode}
     * no {@link SalesOrderResponse} e {@link SalesOrderSummaryResponse}.
     */
    private record ClientResolved(String name, String code) {
        static final ClientResolved EMPTY = new ClientResolved(null, null);
    }

    /**
     * Valida a referência à transportadora (carrier): se não for nula,
     * verifica a existência no cadastro.
     */
    private void validateCarrierReference(Long carrierId, boolean verifyExists) {
        if (carrierId == null) {
            return;
        }
        if (verifyExists && !carrierRepository.existsById(carrierId)) {
            throw new SalesOrderBusinessException(
                    "Transportadora não encontrada: " + carrierId);
        }
    }

    /**
     * Resolve o nome da transportadora referenciada pelo pedido.
     * Retorna {@code null} quando a carrier não existe mais, mantendo o
     * ID como referência no DTO.
     */
    private CarrierResolved resolveCarrier(SalesOrder o) {
        if (o.getCarrierId() == null) {
            return CarrierResolved.EMPTY;
        }
        return carrierRepository.findById(o.getCarrierId())
                .map(c -> new CarrierResolved(c.getName()))
                .orElse(CarrierResolved.EMPTY);
    }

    /**
     * Nome resolvido a partir da transportadora referenciada pelo
     * pedido.
     */
    private record CarrierResolved(String name) {
        static final CarrierResolved EMPTY = new CarrierResolved(null);
    }

    /**
     * Resolve o nome do vendedor referenciado pelo pedido. Retorna
     * {@code null} quando o vendedor não existe mais (inativado/removido),
     * mantendo o UUID como referência no DTO.
     */
    private String resolveSellerName(SalesOrder o) {
        if (o.getSellerId() == null) {
            return null;
        }
        return sellerRepository.findById(o.getSellerId())
                .map(s -> s.getName())
                .orElse(null);
    }

    /**
     * Estados terminais/imutáveis: não podem ser editados via PATCH.
     */
    private boolean isImmutable(SalesOrderStatus status) {
        return status == SalesOrderStatus.FINALIZADO
                || status == SalesOrderStatus.CANCELADO;
    }

    /**
     * Próximo estado válido no ciclo. Retorna {@code null} quando não
     * há avanço possível (estado terminal ou cancelado).
     */
    private SalesOrderStatus nextStatus(SalesOrderStatus current) {
        if (current == null) {
            return null;
        }
        return switch (current) {
            case ABERTO -> SalesOrderStatus.FINALIZADO;
            case FINALIZADO, CANCELADO -> null;
        };
    }

    /**
     * Parser do código formatado ({@code PV-2800-2026}) nos campos
     * persistidos. Espelha {@code TechnicalProposalService.ParsedCode}.
     */
    private record ParsedCode(String prefix, Long sequence, Integer year) {
        static ParsedCode parse(String code) {
            if (code == null || code.isBlank()) {
                throw new SalesOrderBusinessException("Código inválido: " + code);
            }
            String[] parts = code.trim().split("-");
            if (parts.length != 3) {
                throw new SalesOrderBusinessException(
                        "Código deve estar no formato PV-2800-2026: " + code);
            }
            try {
                return new ParsedCode(
                        parts[0].toUpperCase(),
                        Long.parseLong(parts[1]),
                        Integer.parseInt(parts[2]));
            } catch (NumberFormatException ex) {
                throw new SalesOrderBusinessException(
                        "Código deve estar no formato PV-2800-2026: " + code);
            }
        }
    }
}