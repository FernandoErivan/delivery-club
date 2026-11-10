package com.clubedelivery.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// O e-mail nao pode ser alterado aqui: ele e a identidade de login.
public record UpdateProfileRequest(
        @NotBlank(message = "O nome é obrigatório")
        @Size(max = 120, message = "O nome deve ter no máximo 120 caracteres")
        String name,

        @NotBlank(message = "O telefone é obrigatório")
        @Pattern(regexp = "^\\+?[0-9\\s().-]{10,20}$", message = "Telefone inválido")
        String phone
) {
}
