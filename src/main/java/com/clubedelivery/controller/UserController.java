package com.clubedelivery.controller;

import com.clubedelivery.config.OpenApiConfig;
import com.clubedelivery.dto.UpdateProfileRequest;
import com.clubedelivery.dto.UserResponse;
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
}
