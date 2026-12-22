-- 생활 시간 · 알림 대상 끼니(끼니 확인) (API 명세 PATCH /users/me/profile, docs/phase4-issues.md 41번). 알림 예정 시각의 기준
ALTER TABLE user_profiles
    ADD COLUMN wake_time      TIME           NOT NULL DEFAULT '07:00',
    ADD COLUMN fasting_time   TIME           NOT NULL DEFAULT '07:30',
    ADD COLUMN breakfast_time TIME           NOT NULL DEFAULT '08:00',
    ADD COLUMN lunch_time     TIME           NOT NULL DEFAULT '12:30',
    ADD COLUMN dinner_time    TIME           NOT NULL DEFAULT '19:00',
    ADD COLUMN bed_time       TIME           NOT NULL DEFAULT '23:00',
    ADD COLUMN alarm_meals    VARCHAR(10)[]  NOT NULL DEFAULT '{DINNER}';

-- 알림 유형별 켜기/끄기 (ERD notification_settings, 행이 없으면 켬). 빈도 조절 열은 42번에서
CREATE TABLE notification_settings (
    user_id    BIGINT      NOT NULL REFERENCES users (id),
    type       VARCHAR(20) NOT NULL,
    enabled    BOOLEAN     NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (user_id, type)
);
