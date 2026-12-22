-- 복귀 환영 화면을 본 시각 (docs/phase5-issues.md 50번). 그 뒤 기록이 없으면 같은 공백에 다시 보이지 않는다
CREATE TABLE comeback_checks (
    user_id    BIGINT      PRIMARY KEY REFERENCES users (id),
    checked_at TIMESTAMPTZ NOT NULL
);
