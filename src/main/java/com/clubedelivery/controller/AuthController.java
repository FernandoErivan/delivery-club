package com.clubedelivery.controller;

import com.clubedelivery.config.OpenApiConfig;
import com.clubedelivery.dto.AuthResponse;
import com.clubedelivery.dto.ForgotPasswordRequest;
import com.clubedelivery.dto.LoginRequest;
import com.clubedelivery.dto.MessageResponse;
import com.clubedelivery.dto.RegisterRequest;
import com.clubedelivery.dto.ResetPasswordRequest;
import com.clubedelivery.service.AuthService;
import com.clubedelivery.service.PasswordResetService;
import com.clubedelivery.service.TokenRevocationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "Cadastro, login, logout e recuperação de senha")
public class AuthController {

    private final AuthService authService;
    private final TokenRevocationService tokenRevocationService;
    private final PasswordResetService passwordResetService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cadastra um novo usuário e já retorna o token JWT")
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    @Operation(summary = "Autentica e retorna o token JWT")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @Operation(summary = "Encerra a sessão: o token atual é revogado e deixa de valer imediatamente")
    public void logout(@AuthenticationPrincipal Jwt jwt) {
        tokenRevocationService.revoke(jwt.getId(), jwt.getExpiresAt());
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Solicita a redefinição de senha: se a conta existir, envia um link por e-mail",
            description = "A resposta é sempre a mesma, exista a conta ou não (não revela quais e-mails estão cadastrados). "
                    + "Limite de 3 pedidos por hora para cada conta.")
    public MessageResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        passwordResetService.requestReset(request.email());
        return new MessageResponse("Se o e-mail estiver cadastrado, enviaremos as instruções para redefinir a senha.");
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Define uma nova senha usando o token recebido por e-mail",
            description = "O token é de uso único e expira. Ao concluir, todas as sessões antigas da conta são encerradas.")
    public MessageResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwordResetService.resetPassword(request.token(), request.newPassword());
        return new MessageResponse("Senha redefinida com sucesso. Entre com a nova senha.");
    }
}
