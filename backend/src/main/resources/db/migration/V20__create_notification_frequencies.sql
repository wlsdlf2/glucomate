-- 자동 빈도 조절 (docs/phase4-issues.md 42번). 빈도 조절 키(끼니 확인은 끼니별)마다 줄어든 단계. 행이 없으면 FULL
CREATE TABLE notification_frequencies (
    user_id     BIGINT      NOT NULL REFERENCES users (id),
    alarm_key   VARCHAR(30) NOT NULL,
    level       VARCHAR(10) NOT NULL CHECK (level IN ('HALF', 'WEEKLY')),
    adjusted_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (user_id, alarm_key)
);
