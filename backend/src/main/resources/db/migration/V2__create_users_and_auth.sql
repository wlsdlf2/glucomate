-- 사용자 · 소셜 계정 · Refresh 토큰 (docs/notion 5 데이터 설계)
-- refresh_tokens는 ERD에 없어 추가함 (docs/decisions.md). 토큰 원문은 저장하지 않고 SHA-256 해시만 둔다.

CREATE TABLE users
(
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    status       VARCHAR(20)              NOT NULL,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    withdrawn_at TIMESTAMP WITH TIME ZONE
);

CREATE TABLE auth_accounts
(
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id          BIGINT                   NOT NULL REFERENCES users (id),
    provider         VARCHAR(20)              NOT NULL,
    provider_user_id VARCHAR(255)             NOT NULL,
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_auth_accounts_provider_user UNIQUE (provider, provider_user_id)
);

CREATE INDEX ix_auth_accounts_user_id ON auth_accounts (user_id);

CREATE TABLE refresh_tokens
(
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT                   NOT NULL REFERENCES users (id),
    token_hash VARCHAR(64)              NOT NULL,
    issued_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    used_at    TIMESTAMP WITH TIME ZONE,
    revoked_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uq_refresh_tokens_token_hash UNIQUE (token_hash)
);

CREATE INDEX ix_refresh_tokens_user_id ON refresh_tokens (user_id);
