package br.com.toppower.erp_toppower.common.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** O estorno preserva o lançamento e seus documentos para consulta. */
@Getter
@MappedSuperclass
public abstract class PagamentoAuditavel extends BaseEntity {

    @Setter
    @Column(name = "chave_operacao", length = 36, updatable = false)
    private String chaveOperacao;

    @Column(name = "estornado_em")
    private Instant estornadoEm;

    @Column(name = "estornado_por")
    private String estornadoPor;

    @Column(name = "motivo_estorno", length = 500)
    private String motivoEstorno;

    public void estornar(String autor, String motivo) {
        if (estornadoEm != null) {
            throw new IllegalStateException("Pagamento já estornado.");
        }
        estornadoEm = Instant.now();
        estornadoPor = autor;
        motivoEstorno = motivo;
    }
}
