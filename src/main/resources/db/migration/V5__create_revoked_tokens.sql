-- Lista de tokens JWT encerrados (logout) antes de expirar. Cada linha so e util ate o token expirar naturalmente.
CREATE TABLE revoked_tokens (
    jti        VARCHAR(64)  PRIMARY KEY,
    expires_at TIMESTAMPTZ  NOT NULL,
    revoked_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_revoked_tokens_expires ON revoked_tokens (expires_at);
