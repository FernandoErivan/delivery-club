package com.clubedelivery.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EstablishmentRequest(
        @NotBlank(message = "O nome é obrigatório")
        @Size(max = 120, message = "O nome deve ter no máximo 120 caracteres")
        String name,

        @Size(max = 500, message = "A descrição deve ter no máximo 500 caracteres")
        String description,

        @Schema(description = "Uma das categorias oficiais (sem diferenciar maiúsculas de minúsculas, mas com os acentos certos). "
                + "Fora da lista a API responde 400 com as categorias aceitas.",
                example = "Pizzaria")
        @NotBlank(message = "A categoria é obrigatória")
        @Size(max = 60, message = "A categoria deve ter no máximo 60 caracteres")
        String category,

        @Size(max = 500, message = "A URL da imagem deve ter no máximo 500 caracteres")
        String imageUrl
) {
}
