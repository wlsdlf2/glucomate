-- 별사탕 지갑 · 원장 (docs/notion 5 데이터 설계). 원장이 유일한 기준이고 지갑 잔액은 원장 합의 캐시.
CREATE TABLE user_wallets
(
    user_id    BIGINT PRIMARY KEY REFERENCES users (id),
    balance    INTEGER                  NOT NULL CHECK (balance >= 0),
    version    BIGINT                   NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

-- 추가만 하고 수정 · 삭제하지 않는다. detail은 종류 안의 구분(식사 기록의 끼니)으로, 끼니당 1회 상한을 센다 (ERD에 없던 컬럼)
CREATE TABLE reward_ledger
(
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id         BIGINT                   NOT NULL REFERENCES users (id),
    amount          INTEGER                  NOT NULL CHECK (amount <> 0),
    reason          VARCHAR(30)              NOT NULL,
    detail          VARCHAR(20),
    source_type     VARCHAR(20),
    source_id       BIGINT,
    idempotency_key VARCHAR(80)              NOT NULL,
    local_date      DATE                     NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_reward_ledger_idempotency UNIQUE (user_id, idempotency_key)
);

-- 종류별 · 하루 총 상한 집계
CREATE INDEX ix_reward_ledger_user_date_reason ON reward_ledger (user_id, local_date, reason);
