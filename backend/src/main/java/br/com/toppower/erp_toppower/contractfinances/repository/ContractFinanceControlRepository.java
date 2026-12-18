package br.com.toppower.erp_toppower.contractfinances.repository;

import br.com.toppower.erp_toppower.contractfinances.entity.ContractFinanceControl;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Repository dos controles do financeiro de contratos. O isolamento por
 * organização é garantido pelo {@code organizationFilter} (entidade
 * organization-scoped).
 */
public interface ContractFinanceControlRepository
        extends JpaRepository<ContractFinanceControl, Long> {

    /** Controle vinculado a um contrato (cada contrato tem, no máximo, um). */
    Optional<ContractFinanceControl> findByContractId(Long contractId);

    /**
     * Lista paginada com filtros combináveis e opcionais (nenhum filtro =
     * lista tudo): busca por código do contrato ou nome do cliente
     * (case-insensitive, match parcial), intervalo de data de vigência
     * (inclusive), ano da vigência e tipo de cliente ({@code CUSTOMER} =
     * PF, {@code COMPANY} = PJ).
     */
    @Query("""
            SELECT c FROM ContractFinanceControl c
             WHERE (:query IS NULL
                OR LOWER(c.contractCode) LIKE LOWER(CONCAT('%', :query, '%'))
                OR LOWER(c.clientName) LIKE LOWER(CONCAT('%', :query, '%')))
               AND (:from IS NULL OR c.contractDate >= :from)
               AND (:to IS NULL OR c.contractDate <= :to)
               AND (:year IS NULL OR FUNCTION('YEAR', c.contractDate) = :year)
               AND (:clientType IS NULL OR c.clientType = :clientType)
            """)
    Page<ContractFinanceControl> searchControls(@Param("query") String query,
                                                @Param("from") LocalDate from,
                                                @Param("to") LocalDate to,
                                                @Param("year") Integer year,
                                                @Param("clientType") String clientType,
                                                Pageable pageable);
}
