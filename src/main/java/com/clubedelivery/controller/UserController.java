package com.clubedelivery.controller;

import com.clubedelivery.config.OpenApiConfig;
import com.clubedelivery.dto.AuthResponse;
import com.clubedelivery.dto.ChangePasswordRequest;
import com.clubedelivery.dto.UpdateProfileRequest;
import com.clubedelivery.dto.UserResponse;
import com.clubedelivery.service.PasswordChangeService;
import com.clubedelivery.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Tag(name = "Users", description = "Perfil do usuário logado")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
public class UserController {

    private final UserService userService;
    private final PasswordChangeService passwordChangeService;

    @GetMapping("/me")
    @Operation(summary = "Dados do usuário logado")
    public UserResponse me(Authentication authentication) {
        return userService.getMe(authentication.getName());
    }

    @PutMapping("/me")
    @Operation(summary = "Atualiza nome e telefone do usuário logado")
    public UserResponse updateMe(Authentication authentication,
                                 @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateMe(authentication.getName(), request);
    }

    @PutMapping("/me/password")
    @Operation(summary = "Troca a senha do usuário logado",
            description = "Exige a senha atual. Devolve um token NOVO para a sessão atual continuar válida; "
                    + "os demais tokens do usuário (outros dispositivos) deixam de valer. "
                    + "Senha atual incorreta ou nova senha igual à atual: 422, com o campo em \"fields\".")
    public AuthResponse changePassword(Authentication authentication,
                                       @Valid @RequestBody ChangePasswordRequest request) {
        return passwordChangeService.changePassword(authentication.getName(), request);
    }
}
