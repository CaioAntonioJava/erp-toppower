package br.com.toppower.erp_toppower.seller.dto;

import br.com.toppower.erp_toppower.seller.enums.SellerStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;

@Schema(name = "SellerResponse", description = "Representação pública de um vendedor retornado pela API.")
public record SellerResponse(

        @Schema(description = "Identificador único (ID) do vendedor.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        Long id,

        @Schema(description = "Nome completo do vendedor.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        String name,

        @Schema(description = "E-mail de contato do vendedor.", nullable = true)
        String email,

        @Schema(description = "Telefone de contato.", nullable = true)
        String phone,

        @Schema(description = "CPF único do vendedor.", nullable = true)
        String cpf,

        @Schema(description = "Percentual de comissão do vendedor (ex: 5.50 = 5,50%).",
                example = "5.50", nullable = true)
        BigDecimal commissionRate,

        @Schema(description = "Status atual do vendedor.",
                allowableValues = {"ATIVO", "INATIVO"},
                requiredMode = Schema.RequiredMode.REQUIRED)
        SellerStatus status,

        @Schema(description = "Data de criação.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        Instant createdAt,

        @Schema(description = "Data da última atualização.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        Instant updatedAt,

        @Schema(description = "E-mail do usuário que criou o registro.")
        String createdBy,

        @Schema(description = "E-mail do usuário que fez a última atualização.")
        String updatedBy
) {
}
