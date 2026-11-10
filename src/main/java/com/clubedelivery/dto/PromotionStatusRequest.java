package com.clubedelivery.dto;

import com.clubedelivery.model.PromotionStatus;
import jakarta.validation.constraints.NotNull;

public record PromotionStatusRequest(
        @NotNull(message = "O status é obrigatório")
        PromotionStatus status
) {
}
