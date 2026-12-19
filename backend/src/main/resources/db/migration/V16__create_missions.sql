-- 식사를 넣은 실험 (식사 적기의 '실험에 넣기'). record는 검증 없이 저장하고 mission이 자기 실험인지 따진다
ALTER TABLE meal_records ADD COLUMN mission_id BIGINT;

-- 한 주 실험 (ERD user_missions + 대상 · 기준선 표본 수 · 시작일 · 제안한 날 · 결과 확인 시각, docs/phase4-issues.md 34번)
CREATE TABLE user_missions
(
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id           BIGINT       NOT NULL REFERENCES users (id),
    template_code     VARCHAR(10)  NOT NULL,
    insight_id        BIGINT,
    title             VARCHAR(200) NOT NULL,
    reason            VARCHAR(200) NOT NULL,
    target_meal_type  VARCHAR(20),
    target_key        VARCHAR(40),
    target_label      VARCHAR(100),
    slot_from_hour    SMALLINT,
    slot_to_hour      SMALLINT,
    status            VARCHAR(20)  NOT NULL,
    usual_carbs_level VARCHAR(10),
    baseline_avg      SMALLINT,
    baseline_count    SMALLINT,
    target_count      SMALLINT     NOT NULL,
    success_count     SMALLINT     NOT NULL DEFAULT 0,
    suggested_on      DATE         NOT NULL,
    start_date        DATE,
    starts_at         TIMESTAMPTZ,
    ends_at           TIMESTAMPTZ,
    result_checked_at TIMESTAMPTZ,
    created_at        TIMESTAMPTZ  NOT NULL,
    updated_at        TIMESTAMPTZ  NOT NULL,
    CHECK (status IN ('SUGGESTED', 'IN_PROGRESS', 'COMPLETED', 'FAILED', 'EXPIRED', 'DISMISSED')),
    CHECK (success_count >= 0 AND target_count >= 1)
);

CREATE INDEX idx_user_missions_user_status ON user_missions (user_id, status);
CREATE INDEX idx_user_missions_in_progress_ends ON user_missions (ends_at) WHERE status = 'IN_PROGRESS';

-- 실험을 수행한 날 (실험 · 사용자 현지 날짜당 한 줄, 그날 처음 수행한 기록)
CREATE TABLE mission_attempts
(
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_mission_id BIGINT      NOT NULL REFERENCES user_missions (id),
    local_date      DATE        NOT NULL,
    record_type     VARCHAR(20) NOT NULL,
    record_id       BIGINT      NOT NULL,
    performed_at    TIMESTAMPTZ NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL,
    UNIQUE (user_mission_id, local_date)
);
