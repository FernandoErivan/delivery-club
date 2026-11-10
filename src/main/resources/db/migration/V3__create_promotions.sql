CREATE TABLE promotions (
    id               BIGSERIAL    PRIMARY KEY,
    establishment_id BIGINT       NOT NULL REFERENCES establishments (id),
    title            VARCHAR(120) NOT NULL,
    description      VARCHAR(500),
    discount_percent INTEGER      NOT NULL,
    starts_at        TIMESTAMPTZ  NOT NULL,
    expires_at       TIMESTAMPTZ  NOT NULL,
    max_redemptions  INTEGER,
    redeemed_count   INTEGER      NOT NULL DEFAULT 0,
    status           VARCHAR(20)  NOT NULL,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_promotions_discount CHECK (discount_percent BETWEEN 1 AND 100),
    CONSTRAINT ck_promotions_period   CHECK (expires_at > starts_at),
    CONSTRAINT ck_promotions_max      CHECK (max_redemptions IS NULL OR max_redemptions > 0),
    CONSTRAINT ck_promotions_redeemed CHECK (redeemed_count >= 0
                                             AND (max_redemptions IS NULL OR redeemed_count <= max_redemptions)),
    CONSTRAINT ck_promotions_status   CHECK (status IN ('ACTIVE', 'PAUSED', 'EXPIRED'))
);

CREATE INDEX idx_promotions_establishment ON promotions (establishment_id);
CREATE INDEX idx_promotions_status_expires ON promotions (status, expires_at);
