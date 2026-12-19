-- 기기 토큰 · 알림 기록 (docs/notion 5 데이터 설계, docs/phase4-issues.md 40번)
CREATE TABLE device_tokens (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id      BIGINT        NOT NULL REFERENCES users (id),
    platform     VARCHAR(10)   NOT NULL CHECK (platform IN ('ANDROID', 'IOS')),
    -- 한 기기(토큰)는 한 계정: 다른 계정으로 등록하면 주인이 바뀐다
    token        VARCHAR(4096) NOT NULL UNIQUE,
    last_seen_at TIMESTAMPTZ   NOT NULL,
    created_at   TIMESTAMPTZ   NOT NULL
);

CREATE INDEX idx_device_tokens_user ON device_tokens (user_id);

CREATE TABLE notification_logs (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id        BIGINT      NOT NULL REFERENCES users (id),
    type           VARCHAR(20) NOT NULL
        CHECK (type IN ('MEDICATION', 'FASTING', 'POST_MEAL', 'MEAL_CHECK', 'MISSION', 'INSIGHT', 'REMINDER',
                        'REENGAGE')),
    meal_type      VARCHAR(20),
    meal_record_id BIGINT,
    schedule_id    BIGINT,
    -- 같은 날 같은 알림을 두 번 보내지 않게 (유형 · 끼니 · 식사 · 일정을 이은 값)
    dedup_key      VARCHAR(100),
    status         VARCHAR(20) NOT NULL CHECK (status IN ('SCHEDULED', 'SENT', 'FAILED', 'NO_DEVICE', 'CANCELED', 'SKIPPED_BY_CAP')),
    scheduled_at   TIMESTAMPTZ NOT NULL,
    sent_at        TIMESTAMPTZ,
    response       VARCHAR(30),
    responded_at   TIMESTAMPTZ,
    created_at     TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_notification_logs_user_type_sent ON notification_logs (user_id, type, sent_at DESC);
CREATE UNIQUE INDEX uq_notification_logs_dedup ON notification_logs (user_id, dedup_key) WHERE dedup_key IS NOT NULL;
