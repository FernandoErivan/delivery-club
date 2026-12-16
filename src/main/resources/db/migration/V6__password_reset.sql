-- Versao da senha: sobe a cada troca. Os tokens JWT carregam a versao em que foram emitidos;
-- ao redefinir a senha, todos os tokens antigos deixam de valer.
ALTER TABLE users ADD COLUMN password_version INTEGER NOT NULL DEFAULT 0;

-- Tokens de redefinicao de senha. Guarda apenas o SHA-256 do token (o valor real so existe no e-mail).
CREATE TABLE password_reset_tokens (
    id         BIGSERIAL   PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uk_password_reset_token_hash UNIQUE (token_hash)
);

CREATE INDEX idx_password_reset_user_created ON password_reset_tokens (user_id, created_at);
