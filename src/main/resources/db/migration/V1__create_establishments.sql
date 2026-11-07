CREATE TABLE establishments (
    id          BIGSERIAL    PRIMARY KEY,
    name        VARCHAR(120) NOT NULL,
    description VARCHAR(500),
    category    VARCHAR(60)  NOT NULL,
    image_url   VARCHAR(500),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_establishments_category ON establishments (lower(category));
