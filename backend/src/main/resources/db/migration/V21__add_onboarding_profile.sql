-- 남은 온보딩 (docs/phase4-issues.md 44번, ERD user_profiles). 끼니 시각 null = 안 먹음
ALTER TABLE user_profiles
    ADD COLUMN diabetes_type          VARCHAR(10) NULL CHECK (diabetes_type IN ('TYPE1', 'TYPE2', 'PRE', 'OTHER', 'NONE')),
    ADD COLUMN primary_measure        VARCHAR(10) NULL CHECK (primary_measure IN ('FASTING', 'POST_MEAL')),
    ADD COLUMN uses_medication        BOOLEAN     NULL,
    ADD COLUMN onboarding_completed_at TIMESTAMPTZ NULL,
    ALTER COLUMN breakfast_time DROP NOT NULL,
    ALTER COLUMN lunch_time DROP NOT NULL,
    ALTER COLUMN dinner_time DROP NOT NULL;
