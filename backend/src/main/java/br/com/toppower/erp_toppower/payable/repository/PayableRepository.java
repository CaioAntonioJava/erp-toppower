package br.com.toppower.erp_toppower.payable.repository;

import br.com.toppower.erp_toppower.payable.entity.Payable;
import br.com.toppower.erp_toppower.payable.enums.PayableStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PayableRepository extends JpaRepository<Payable, Long>,
        JpaSpecificationExecutor<Payable> {

    /** Serializa alterações do mesmo registro antes de consultar os dados dependentes. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Payable> findForUpdateById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payable p where p.boletoId = :id and p.status <> br.com.toppower.erp_toppower.payable.enums.PayableStatus.CANCELADO")
    Optional<Payable> bloquearContaDoBoleto(@Param("id") Long id);

    /**
     * Busca a conta a pagar vinculada a um boleto (a primeira não
     * cancelada, se houver). Usado para idempotência da geração
     * automática a partir de boletos.
     */
    @Query("""
            SELECT p FROM Payable p
            WHERE p.boletoId = :boletoId
              AND p.status <> br.com.toppower.erp_toppower.payable.enums.PayableStatus.CANCELADO
            """)
    Optional<Payable> findActiveByBoletoId(@Param("boletoId") Long boletoId);

    /**
     * Busca conta a pagar ativa (não cancelada) pelo número da nota de
     * compra (NF-e). Usado para idempotência na importação de XML.
     */
    @Query("""
            SELECT p FROM Payable p
            WHERE p.purchaseInvoiceNumber = :purchaseInvoiceNumber
              AND p.status <> br.com.toppower.erp_toppower.payable.enums.PayableStatus.CANCELADO
            """)
    Optional<Payable> findActiveByPurchaseInvoiceNumber(@Param("purchaseInvoiceNumber") String purchaseInvoiceNumber);

    /**
     * Busca conta a pagar ativa (não cancelada) pela Chave de Acesso da
     * NF-e (44 dígitos). Critério primário de idempotência na importação
     * de XML — a chave de acesso é única nacionalmente.
     */
    @Query("""
            SELECT p FROM Payable p
            WHERE p.purchaseInvoiceAccessKey = :accessKey
              AND p.status <> br.com.toppower.erp_toppower.payable.enums.PayableStatus.CANCELADO
            """)
    Optional<Payable> findActiveByPurchaseInvoiceAccessKey(@Param("accessKey") String accessKey);
}