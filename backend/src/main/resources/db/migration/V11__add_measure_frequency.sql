-- 측정 빈도 (docs/notion 5 데이터 설계 user_profiles.measure_frequency). 짝 완성 별사탕의 대상 끼니 수 · 측정 빈도 맞춤에 쓴다.
-- 입력 화면은 남은 온보딩(Phase 4 묶음 4-8)에서 만든다. 그 전까지는 기본값 '하루 1~2회'.
ALTER TABLE user_profiles
    ADD COLUMN measure_frequency VARCHAR(20) NOT NULL DEFAULT 'DAILY_1_2'
        CHECK (measure_frequency IN ('LESS_THAN_DAILY', 'DAILY_1_2', 'DAILY_3_PLUS', 'CGM'));
