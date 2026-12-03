-- Схема базы данных сервера StalZone Companion.
-- Соответствует ER-диаграмме docs/diagrams/08-er.png.

CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE TABLE device_tokens (
    id            BIGSERIAL PRIMARY KEY,
    install_id    UUID        NOT NULL UNIQUE,
    token_hash    CHAR(64)    NOT NULL UNIQUE,
    app_version   VARCHAR(20) NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at    TIMESTAMPTZ NOT NULL,
    last_seen_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_device_tokens_expires_at ON device_tokens (expires_at);

CREATE TABLE error_log (
    id               BIGSERIAL PRIMARY KEY,
    request_id       VARCHAR(32) NOT NULL,
    device_token_id  BIGINT      NULL REFERENCES device_tokens (id) ON DELETE SET NULL,
    method           VARCHAR(8)  NOT NULL,
    path             TEXT        NOT NULL,
    status           SMALLINT    NOT NULL,
    code             VARCHAR(40) NOT NULL,
    message          TEXT        NOT NULL,
    duration_ms      INTEGER     NOT NULL,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_error_log_created_at ON error_log (created_at);

CREATE TABLE exbo_tokens (
    id                BIGSERIAL PRIMARY KEY,
    api_url           TEXT        NOT NULL,
    access_token_enc  BYTEA       NOT NULL,
    is_demo           BOOLEAN     NOT NULL,
    obtained_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at        TIMESTAMPTZ NOT NULL,
    revoked_at        TIMESTAMPTZ NULL
);

CREATE TABLE clan_sync (
    region      VARCHAR(8)  PRIMARY KEY,
    synced_at   TIMESTAMPTZ NOT NULL,
    clan_count  INTEGER     NOT NULL,
    status      VARCHAR(16) NOT NULL
);

CREATE TABLE clans (
    id            UUID        NOT NULL,
    region        VARCHAR(8)  NOT NULL REFERENCES clan_sync (region) ON DELETE CASCADE,
    name          TEXT        NOT NULL,
    name_lower    TEXT        NOT NULL,
    tag           VARCHAR(16) NOT NULL,
    level         SMALLINT    NOT NULL,
    member_count  INTEGER     NOT NULL,
    alliance      VARCHAR(32) NOT NULL,
    PRIMARY KEY (id, region)
);
CREATE INDEX idx_clans_region ON clans (region);
CREATE INDEX idx_clans_name_trgm ON clans USING gin (name_lower gin_trgm_ops);

CREATE TABLE catalog_versions (
    version        VARCHAR(32) PRIMARY KEY,
    source_commit  CHAR(40)    NULL,
    item_count     INTEGER     NOT NULL,
    size_bytes     BIGINT      NOT NULL,
    sha256         CHAR(64)    NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE items (
    id               VARCHAR(10) PRIMARY KEY,
    catalog_version  VARCHAR(32) NOT NULL REFERENCES catalog_versions (version),
    name             TEXT        NOT NULL,
    name_lower       TEXT        NOT NULL,
    category         VARCHAR(64) NOT NULL,
    rank             VARCHAR(16) NULL,
    slots            SMALLINT    NULL,
    icon_path        TEXT        NOT NULL,
    stats            JSONB       NOT NULL
);
CREATE INDEX idx_items_name_trgm ON items USING gin (name_lower gin_trgm_ops);

CREATE TABLE weapon_models (
    id          BIGSERIAL PRIMARY KEY,
    item_id     VARCHAR(10) NOT NULL UNIQUE REFERENCES items (id),
    title       VARCHAR(80) NOT NULL,
    file_path   TEXT        NOT NULL,
    size_bytes  BIGINT      NOT NULL,
    sha256      CHAR(64)    NOT NULL,
    author      VARCHAR(80) NULL,
    license     VARCHAR(40) NOT NULL,
    source_url  TEXT        NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
