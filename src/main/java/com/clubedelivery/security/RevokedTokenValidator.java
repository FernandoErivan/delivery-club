package com.clubedelivery.security;

import com.clubedelivery.repository.RevokedTokenRepository;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

// Recusa tokens cujo "jti" esta na lista de revogados (usuario fez logout).
public class RevokedTokenValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2Error REVOKED =
            new OAuth2Error("invalid_token", "O token foi revogado", null);

    private final RevokedTokenRepository repository;

    public RevokedTokenValidator(RevokedTokenRepository repository) {
        this.repository = repository;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        String jti = jwt.getId();
        // Sem "jti" (token antigo, emitido antes do logout existir): segue valido ate expirar
        if (jti != null && repository.existsById(jti)) {
            return OAuth2TokenValidatorResult.failure(REVOKED);
        }
        return OAuth2TokenValidatorResult.success();
    }
}
