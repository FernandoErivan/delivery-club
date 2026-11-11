CREATE TABLE coupons (
    id           BIGSERIAL   PRIMARY KEY,
    code         VARCHAR(20) NOT NULL,
    user_id      BIGINT      NOT NULL REFERENCES users (id),
    promotion_id BIGINT      NOT NULL REFERENCES promotions (id),
    status       VARCHAR(20) NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uk_coupons_code UNIQUE (code),
    -- regra de negocio garantida no banco: um usuario resgata a mesma promocao uma unica vez
    CONSTRAINT uk_coupons_user_promotion UNIQUE (user_id, promotion_id),
    CONSTRAINT ck_coupons_status CHECK (status IN ('AVAILABLE', 'USED', 'EXPIRED'))
);

CREATE INDEX idx_coupons_promotion ON coupons (promotion_id);

CREATE TABLE coupon_usages (
    id        BIGSERIAL   PRIMARY KEY,
    coupon_id BIGINT      NOT NULL REFERENCES coupons (id),
    used_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    -- um cupom so pode ser utilizado uma vez
    CONSTRAINT uk_coupon_usages_coupon UNIQUE (coupon_id)
);
