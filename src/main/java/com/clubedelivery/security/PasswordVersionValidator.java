package com.clubedelivery.security;

import com.clubedelivery.repository.UserRepository;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Optional;

// Recusa tokens emitidos antes da ultima troca de senha (a claim "pv" e a versao da senha no momento do login).
// Tokens antigos, sem a claim, contam como versao 0 e continuam validos ate o usuario trocar a senha.
public class PasswordVersionValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2Error OUTDATED =
            new OAuth2Error("invalid_token", "A sessão foi encerrada porque a senha foi alterada", null);

    private final UserRepository users;

    public PasswordVersionValidator(UserRepository users) {
        this.users = users;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        Optional<Integer> currentVersion = users.findPasswordVersionByEmail(jwt.getSubject());
        if (currentVersion.isEmpty()) {
            return OAuth2TokenValidatorResult.failure(OUTDATED); // conta inexistente: o token nao vale
        }
        Object claim = jwt.getClaim("pv");
        int tokenVersion = claim instanceof Number number ? number.intValue() : 0;
        return tokenVersion == currentVersion.get()
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(OUTDATED);
    }
}
