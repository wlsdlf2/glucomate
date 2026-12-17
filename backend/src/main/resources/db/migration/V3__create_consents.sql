-- 동의 이력 (docs/notion 5 데이터 설계). 덮어쓰지 않고 동의 · 철회마다 행을 추가한다.
-- type에 AGE_14_OR_OLDER(만 14세 이상 확인)를 추가함 (docs/decisions.md).

CREATE TABLE consents
(
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT                   NOT NULL REFERENCES users (id),
    type       VARCHAR(30)              NOT NULL,
    version    VARCHAR(30)              NOT NULL,
    agreed     BOOLEAN                  NOT NULL,
    agreed_at  TIMESTAMP WITH TIME ZONE,
    revoked_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX ix_consents_user_id ON consents (user_id);
