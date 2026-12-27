package com.clubedelivery.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank(message = "A senha atual é obrigatória")
        @Size(max = 72, message = "A senha atual deve ter no máximo 72 caracteres")
        String currentPassword,

        @NotBlank(message = "A nova senha é obrigatória")
        @Size(min = 8, max = 72, message = "A senha deve ter entre 8 e 72 caracteres")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$",
                message = "A senha deve conter ao menos uma letra e um número")
        String newPassword
) {

    // Nunca expõe as senhas, nem por engano em um log.
    @Override
    public String toString() {
        return "ChangePasswordRequest[***]";
    }
}
