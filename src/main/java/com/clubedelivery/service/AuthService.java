package com.clubedelivery.service;

import com.clubedelivery.dto.AuthResponse;
import com.clubedelivery.dto.LoginRequest;
import com.clubedelivery.dto.RegisterRequest;
import com.clubedelivery.dto.UserResponse;
import com.clubedelivery.model.Role;
import com.clubedelivery.model.User;
import com.clubedelivery.security.JwtService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class AuthService {

    private static final String TOKEN_TYPE = "Bearer";

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    private final String dummyHash;

    public AuthService(UserService userService, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.dummyHash = passwordEncoder.encode("senha-inexistente");
    }

    // Cadastro publico: o perfil e sempre USER (nunca vem do cliente). Ja devolve o token.
    public AuthResponse register(RegisterRequest request) {
        User user = userService.create(
                request.name(), request.email(), request.phone(), request.password(), Role.USER);
        return buildResponse(user);
    }

    public AuthResponse login(LoginRequest request) {
        Optional<User> found = userService.findByEmail(request.email());

        String hash = found.map(User::getPasswordHash).orElse(dummyHash);
        boolean passwordMatches = passwordEncoder.matches(request.password(), hash);

        if (found.isEmpty() || !passwordMatches) {
            throw new BadCredentialsException("Credenciais inválidas");
        }
        return buildResponse(found.get());
    }

    // Visivel no pacote: o PasswordChangeService tambem precisa emitir um token novo.
    AuthResponse buildResponse(User user) {
        return new AuthResponse(
                jwtService.generateToken(user),
                TOKEN_TYPE,
                jwtService.getExpirationSeconds(),
                UserResponse.from(user));
    }
}