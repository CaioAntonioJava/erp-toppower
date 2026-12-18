package br.com.toppower.erp_toppower.seller.service;

import br.com.toppower.erp_toppower.common.dto.PagedResponse;
import br.com.toppower.erp_toppower.seller.dto.SellerCreateRequest;
import br.com.toppower.erp_toppower.seller.dto.SellerResponse;
import br.com.toppower.erp_toppower.seller.dto.SellerUpdateRequest;
import br.com.toppower.erp_toppower.seller.entity.Seller;
import br.com.toppower.erp_toppower.seller.enums.SellerStatus;
import br.com.toppower.erp_toppower.seller.exception.DuplicateSellerCpfException;
import br.com.toppower.erp_toppower.seller.exception.DuplicateSellerEmailException;
import br.com.toppower.erp_toppower.seller.exception.SellerNotFoundException;
import br.com.toppower.erp_toppower.seller.mapper.SellerMapper;
import br.com.toppower.erp_toppower.seller.repository.SellerRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class SellerService {

    private final SellerRepository sellerRepository;

    public SellerService(SellerRepository sellerRepository) {
        this.sellerRepository = sellerRepository;
    }

    @Transactional
    public SellerResponse create(SellerCreateRequest request) {
        if (request.cpf() != null && sellerRepository.existsByCpf(request.cpf())) {
            throw new DuplicateSellerCpfException(request.cpf());
        }
        if (request.email() != null && sellerRepository.existsByEmail(request.email())) {
            throw new DuplicateSellerEmailException(request.email());
        }
        Seller seller = SellerMapper.toEntity(request);
        Seller saved = sellerRepository.save(seller);
        return SellerMapper.toResponse(saved);
    }

    /**
     * Lista paginada de vendedores. Se {@code status} for nulo, retorna todos
     * (ativos e inativos); caso contrário filtra pelo status informado.
     */
    @Transactional(readOnly = true)
    public PagedResponse<SellerResponse> getAll(SellerStatus status, Pageable pageable) {
        Page<Seller> page = (status == null)
                ? sellerRepository.findAll(pageable)
                : sellerRepository.findByStatus(status, pageable);
        Page<SellerResponse> mapped = page.map(SellerMapper::toResponse);
        return PagedResponse.from(mapped);
    }

    /**
     * Lista paginada apenas de vendedores com status {@link SellerStatus#ATIVO}.
     * Atalho semântico para uso interno (relatórios, jobs). Para a API pública,
     * use {@code getAll(SellerStatus.ATIVO, pageable)}.
     */
    @Transactional(readOnly = true)
    public PagedResponse<SellerResponse> findActive(Pageable pageable) {
        Page<SellerResponse> mapped = sellerRepository
                .findByStatus(SellerStatus.ATIVO, pageable)
                .map(SellerMapper::toResponse);
        return PagedResponse.from(mapped);
    }

    /**
     * Lista paginada apenas de vendedores com status {@link SellerStatus#INATIVO}.
     * Útil para relatórios internos de vendedores a serem reativados ou desligados.
     */
    @Transactional(readOnly = true)
    public PagedResponse<SellerResponse> findInactive(Pageable pageable) {
        Page<SellerResponse> mapped = sellerRepository
                .findByStatus(SellerStatus.INATIVO, pageable)
                .map(SellerMapper::toResponse);
        return PagedResponse.from(mapped);
    }

    @Transactional(readOnly = true)
    public SellerResponse getById(Long id) {
        return sellerRepository.findById(id)
                .map(SellerMapper::toResponse)
                .orElseThrow(() -> new SellerNotFoundException(id));
    }

    @Transactional
    public SellerResponse update(Long id, SellerUpdateRequest request) {
        Seller seller = sellerRepository.findById(id)
                .orElseThrow(() -> new SellerNotFoundException(id));

        if (StringUtils.hasText(request.cpf()) && !request.cpf().equals(seller.getCpf())
                && sellerRepository.existsByCpf(request.cpf())) {
            throw new DuplicateSellerCpfException(request.cpf());
        }

        if (StringUtils.hasText(request.email()) && !request.email().equals(seller.getEmail())
                && sellerRepository.existsByEmail(request.email())) {
            throw new DuplicateSellerEmailException(request.email());
        }

        SellerMapper.applyUpdate(seller, request);
        Seller saved = sellerRepository.save(seller);
        return SellerMapper.toResponse(saved);
    }

    /**
     * Soft delete: não remove fisicamente o registro, apenas altera o status para INATIVO.
     * Preserva o histórico de auditoria e referências em vendas.
     * Acesso restrito a administradores.
     */
    @Transactional
    public void softDelete(Long id) {
        Seller seller = sellerRepository.findById(id)
                .orElseThrow(() -> new SellerNotFoundException(id));
        seller.setStatus(SellerStatus.INATIVO);
        sellerRepository.save(seller);
    }

    /**
     * Reativa um vendedor inativo, alterando o status para ATIVO.
     * Útil para reativar vendedores desligados temporariamente.
     * Acesso restrito a administradores.
     */
    @Transactional
    public SellerResponse activate(Long id) {
        Seller seller = sellerRepository.findById(id)
                .orElseThrow(() -> new SellerNotFoundException(id));
        seller.setStatus(SellerStatus.ATIVO);
        Seller saved = sellerRepository.save(seller);
        return SellerMapper.toResponse(saved);
    }
}
