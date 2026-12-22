package br.com.toppower.erp_toppower.contract.repository;

import br.com.toppower.erp_toppower.contract.entity.Contract;
import br.com.toppower.erp_toppower.contract.enums.ContractStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Optional;

@Repository
public interface ContractRepository extends JpaRepository<Contract, Long>,
        JpaSpecificationExecutor<Contract> {

    /**
     * Busca um contrato pelo código formatado decomposto nos campos
     * persistidos ({@code prefix}, {@code sequence}, {@code year}).
     */
    Optional<Contract> findByPrefixAndSequenceAndYear(String prefix, Long sequence, Integer year);

    /**
     * Retorna o maior número de sequência já emitido para o ano e
     * Organization informados. Usado para gerar o próximo código
     * sequencial (reseta a {@code 1} quando o ano muda; cada
     * Organization tem sua própria sequência).
     *
     * <p>Retorna {@code null} quando ainda não houver nenhum contrato
     * para a combinação (year, organization_uuid) informada. Nesse
     * caso, o serviço usa {@code 1} como ponto de partida.</p>
     */
    @Query("""
            SELECT MAX(c.sequence) FROM Contract c
            WHERE c.year = :year AND c.organizationId = :organizationId
            """)
    Long findMaxSequenceByYearAndOrganizationId(Integer year, Long organizationId);

    /**
     * Busca flexível por texto (opcional), status (opcional) e filtros
     * avançados de listagem (todos opcionais):
     * <ul>
     *   <li>{@code from}/{@code to} — intervalo da data de vigência
     *       (inclusive);</li>
     *   <li>{@code year} — ano da vigência;</li>
     *   <li>{@code clientType} — {@code CUSTOMER} (PF) ou
     *       {@code COMPANY} (PJ).</li>
     * </ul>
     * Quando {@code query} é informado, busca case-insensitive no
     * código (via prefix/sequence/year — nas formas bruta
     * {@code CL-1-2026} e formatada com padding {@code CL-001-2026},
     * espelhando {@code Contract#formattedCode()}), no título ou na
     * descrição.
     */
    @Query("""
            SELECT c FROM Contract c
            WHERE (:status IS NULL OR c.status = :status)
              AND (:query IS NULL
                OR LOWER(c.title) LIKE LOWER(CONCAT('%', :query, '%'))
                OR LOWER(c.description) LIKE LOWER(CONCAT('%', :query, '%'))
                OR LOWER(CONCAT(c.prefix, '-', c.sequence, '-', c.year)) LIKE LOWER(CONCAT('%', :query, '%'))
                OR LOWER(CONCAT(c.prefix, '-',
                    CASE WHEN c.sequence < 10 THEN '00'
                         WHEN c.sequence < 100 THEN '0'
                         ELSE '' END,
                    c.sequence, '-', c.year)) LIKE LOWER(CONCAT('%', :query, '%')))
              AND (:from IS NULL OR c.validityDate >= :from)
              AND (:to IS NULL OR c.validityDate <= :to)
              AND (:year IS NULL OR FUNCTION('YEAR', c.validityDate) = :year)
              AND (:clientType IS NULL
                OR (:clientType = 'CUSTOMER' AND c.customerId IS NOT NULL)
                OR (:clientType = 'COMPANY' AND c.companyId IS NOT NULL))
            """)
    Page<Contract> searchByQuery(@Param("status") ContractStatus status,
                                 @Param("query") String query,
                                 @Param("from") LocalDate from,
                                 @Param("to") LocalDate to,
                                 @Param("year") Integer year,
                                 @Param("clientType") String clientType,
                                 Pageable pageable);

    /**
     * Listagem paginada com os filtros avançados opcionais (mesma
     * semântica de {@link #searchByQuery}, sem o filtro de texto):
     * status, intervalo de vigência, ano e tipo de cliente.
     */
    @Query("""
            SELECT c FROM Contract c
            WHERE (:status IS NULL OR c.status = :status)
              AND (:from IS NULL OR c.validityDate >= :from)
              AND (:to IS NULL OR c.validityDate <= :to)
              AND (:year IS NULL OR FUNCTION('YEAR', c.validityDate) = :year)
              AND (:clientType IS NULL
                OR (:clientType = 'CUSTOMER' AND c.customerId IS NOT NULL)
                OR (:clientType = 'COMPANY' AND c.companyId IS NOT NULL))
            """)
    Page<Contract> listAll(@Param("status") ContractStatus status,
                           @Param("from") LocalDate from,
                           @Param("to") LocalDate to,
                           @Param("year") Integer year,
                           @Param("clientType") String clientType,
                           Pageable pageable);
}