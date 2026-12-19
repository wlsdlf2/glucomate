-- 화면 테마 (기능 명세 F-10): 무료 선택, 기본 하늘
ALTER TABLE user_profiles ADD COLUMN theme VARCHAR(20) NOT NULL DEFAULT 'SKY';
