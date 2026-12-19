-- 복약 일정 · 체크 (docs/notion 5 데이터 설계, docs/phase4-issues.md 38번). 별칭(약 이름)은 건강정보
CREATE TABLE medication_schedules (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id      BIGINT       NOT NULL REFERENCES users (id),
    slot         VARCHAR(20)  NOT NULL
        CHECK (slot IN ('WAKE_UP', 'BEFORE_BREAKFAST', 'AFTER_BREAKFAST', 'AFTER_LUNCH', 'BEFORE_DINNER',
                        'AFTER_DINNER', 'BEDTIME', 'CUSTOM')),
    custom_time  TIME,
    labels       VARCHAR(40)[] NOT NULL DEFAULT '{}',
    repeat_type  VARCHAR(20)  NOT NULL CHECK (repeat_type IN ('DAILY', 'DAYS_OF_WEEK', 'WEEKLY')),
    -- 1 = 월 ~ 7 = 일 (ISO)
    days_of_week SMALLINT[]   NOT NULL DEFAULT '{}',
    active       BOOLEAN      NOT NULL DEFAULT TRUE,
    -- 지운(비활성화한) 시각: 지난 날짜를 그날 있던 일정 기준으로 보여 줄 때
    deactivated_at TIMESTAMPTZ,
    created_at   TIMESTAMPTZ  NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL,
    CHECK ((slot = 'CUSTOM') = (custom_time IS NOT NULL))
);

CREATE INDEX idx_medication_schedules_user ON medication_schedules (user_id, active);

CREATE TABLE medication_logs (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    schedule_id    BIGINT      NOT NULL REFERENCES medication_schedules (id),
    user_id        BIGINT      NOT NULL REFERENCES users (id),
    scheduled_date DATE        NOT NULL,
    status         VARCHAR(10) NOT NULL CHECK (status IN ('TAKEN', 'MISSED')),
    source         VARCHAR(20) NOT NULL CHECK (source IN ('NOTIFICATION', 'HOME', 'MEAL_FLOW')),
    checked_at     TIMESTAMPTZ NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL,
    -- 같은 날 같은 시점은 1건, 다시 체크하면 수정
    UNIQUE (schedule_id, scheduled_date)
);

CREATE INDEX idx_medication_logs_user_date ON medication_logs (user_id, scheduled_date);

-- 자리(시점, 직접 시각이면 시각까지)마다 활성 일정은 하나
CREATE UNIQUE INDEX uq_medication_schedules_active_slot
    ON medication_schedules (user_id, slot, COALESCE(custom_time, TIME '00:00')) WHERE active;
