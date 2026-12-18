package br.com.toppower.erp_toppower.seller.entity;

import br.com.toppower.erp_toppower.person.entity.BasePerson;
import br.com.toppower.erp_toppower.seller.enums.SellerStatus;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Entidade que representa um vendedor do sistema.
 *
 * <p><b>Cadeia de herança (em cascata):</b></p>
 * <pre>
 *   Seller
 *     └─ extends BasePerson        (campos: name, email, phone, cpf)
 *           └─ extends BaseEntity  (campos: uuid, createdAt, updatedAt, createdBy, updatedBy)
 * </pre>
 *
 * <p>Embora {@code Seller} declare apenas {@code extends BasePerson},
 * a herança em cadeia garante que ele também herda todos os campos de
 * {@code BaseEntity}: identificador UUID e auditoria completa
 * (createdAt, updatedAt, createdBy, updatedBy).</p>
 *
 * <p>O atributo {@code commissionRate} armazena o percentual de
 * comissão do vendedor, em formato decimal
 * (ex: 5.50 representa 5,50% de comissão sobre a venda).</p>
 *
 * <p>O atributo {@code status} indica se o vendedor está ativo
 * (pode receber vendas) ou inativo. Default = ATIVO no momento
 * da persistência inicial.</p>
 */
@Entity
@AttributeOverride(name = "cpf", column = @Column(name = "cpf", length = 14))
@AttributeOverride(name = "email", column = @Column(name = "email", length = 150))
@Table(name = "sellers",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_sellers_org_cpf",
                columnNames = {"organization_id", "cpf"}))
@Getter
@Setter
@NoArgsConstructor
public class Seller extends BasePerson {

    /**
     * Percentual de comissão do vendedor.
     * <p>Exemplos: 5.00 = 5%, 12.50 = 12,5%, 100.00 = 100%.</p>
     * <p>Precisão: até 999.99% (precision=5, scale=2).</p>
     * <p>Campo opcional: aceita {@code null} (vendedor ainda sem comissão
     * configurada) ou {@code 0.00} (vendedor sem comissão).</p>
     */
    @Column(name = "commission_rate", precision = 5, scale = 2)
    private BigDecimal commissionRate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SellerStatus status;

    /**
     * Inicialização do vendedor antes de persistir.
     * Garante que o status seja {@link SellerStatus#ATIVO} quando não for informado.
     * Não sobrescreve valores já definidos pelo chamador.
     */
    @PrePersist
    private void onPrePersist() {
        if (status == null) {
            status = SellerStatus.ATIVO;
        }
    }
}
