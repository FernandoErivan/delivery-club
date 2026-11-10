package com.clubedelivery.dto;

import com.clubedelivery.model.PromotionStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record PromotionRequest(
        @NotNull(message = "O estabelecimento é obrigatório")
        Long establishmentId,

        @NotBlank(message = "O título é obrigatório")
        @Size(max = 120, message = "O título deve ter no máximo 120 caracteres")
        String title,

        @Size(max = 500, message = "A descrição deve ter no máximo 500 caracteres")
        String description,

        @NotNull(message = "O desconto é obrigatório")
        @Min(value = 1, message = "O desconto deve ser de no mínimo 1%")
        @Max(value = 100, message = "O desconto deve ser de no máximo 100%")
        Integer discountPercent,

        @NotNull(message = "A data de início é obrigatória")
        @Schema(example = "2026-12-01T00:00:00Z", description = "Formato ISO-8601 (use Z ou offset, ex.: -03:00)")
        Instant startsAt,

        @NotNull(message = "A data de término é obrigatória")
        @Schema(example = "2026-12-31T23:59:59Z", description = "Deve ser posterior ao início")
        Instant expiresAt,

        @Min(value = 1, message = "A quantidade máxima de resgates deve ser de no mínimo 1")
        @Schema(description = "Opcional. Vazio = ilimitado")
        Integer maxRedemptions,

        @Schema(description = "Opcional. Na criação, o padrão é ACTIVE; na edição, vazio mantém o atual")
        PromotionStatus status
) {
}
