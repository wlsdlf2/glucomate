-- 자동 빈도 조절 (docs/phase4-issues.md 42번). 빈도 조절 키(끼니 확인은 끼니별)마다 단계. 행이 없으면 조절한 적 없음(FULL).
-- 원래대로 돌아와도 행을 FULL로 남긴다: adjusted_at 뒤에 보낸 알림부터 다시 세기 위해
CREATE TABLE notification_frequencies (
    user_id     BIGINT      NOT NULL REFERENCES users (id),
    alarm_key   VARCHAR(30) NOT NULL,
    level       VARCHAR(10) NOT NULL CHECK (level IN ('FULL', 'HALF', 'WEEKLY')),
    adjusted_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (user_id, alarm_key)
);
