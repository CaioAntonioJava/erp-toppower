package br.com.toppower.erp_toppower.contract.enums;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Tipo de cliente vinculado a um contrato (ou ao retrato comercial no
 * controle do financeiro de contratos).
 *
 * <ul>
 *   <li>{@link #CUSTOMER} — pessoa física, cadastro de
 *       {@code Customer} (PF);</li>
 *   <li>{@link #COMPANY} — pessoa jurídica, cadastro de
 *       {@code Company} (PJ).</li>
 * </ul>
 *
 * <p>Usado como filtro nas listagens de contratos e de controles do
 * financeiro. Tipado no controller para que valores inválidos retornem
 * 400 automaticamente em vez de filtrar silenciosamente para zero linhas.</p>
 */
@Schema(name = "ContractClientType",
        description = "Tipo de cliente vinculado: CUSTOMER (PF) ou COMPANY (PJ).",
        allowableValues = {"CUSTOMER", "COMPANY"})
public enum ContractClientType {
    CUSTOMER,
    COMPANY
}
