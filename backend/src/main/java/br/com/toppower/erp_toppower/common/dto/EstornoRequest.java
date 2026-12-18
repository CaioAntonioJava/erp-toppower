package br.com.toppower.erp_toppower.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EstornoRequest(
        @NotBlank(message = "Informe o motivo do estorno.")
        @Size(max = 500, message = "O motivo deve ter no máximo 500 caracteres.")
        String motivo
) {
}
