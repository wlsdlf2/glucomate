-- 사용자 프로필 최소 버전 (docs/notion 5 데이터 설계의 user_profiles 중 Phase 2 7번에 필요한 컬럼).
-- 나머지 컬럼(닉네임 · 당뇨 유형 · 평소 시각 · 측정 빈도 · 테마 등)은 쓰는 기능에서 추가한다.

CREATE TABLE user_profiles
(
    user_id                 BIGINT PRIMARY KEY REFERENCES users (id),
    timezone                VARCHAR(64)              NOT NULL,
    fasting_target_min      INTEGER                  NOT NULL,
    fasting_target_max      INTEGER                  NOT NULL,
    post_meal_target_min    INTEGER,
    post_meal_target_max    INTEGER                  NOT NULL,
    post_meal_alarm_minutes INTEGER                  NOT NULL,
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at              TIMESTAMP WITH TIME ZONE NOT NULL
);

-- 이미 있는 사용자는 기본값으로 채운다 (application.yml의 기본값과 같음)
INSERT INTO user_profiles (user_id, timezone, fasting_target_min, fasting_target_max, post_meal_target_min,
                           post_meal_target_max, post_meal_alarm_minutes, created_at, updated_at)
SELECT id, 'Asia/Seoul', 80, 130, NULL, 180, 120, now(), now()
FROM users;
