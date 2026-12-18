-- 식사-혈당 짝 (docs/notion 5 데이터 설계의 meal_glucose_pairs). 식사당 1행, 식후 값이 있을 때만 만든다.
-- other_meal_between은 ERD에 없던 칸: 식사 ~ 식후 측정 사이에 다른 식사가 있었는지 (docs/decisions.md).

CREATE TABLE meal_glucose_pairs
(
    meal_record_id      BIGINT PRIMARY KEY REFERENCES meal_records (id),
    before_glucose_id   BIGINT REFERENCES glucose_records (id),
    after_glucose_id    BIGINT                   NOT NULL REFERENCES glucose_records (id),
    -- 식후 - 식전. 식전 값이 있을 때만
    rise_mg_dl          SMALLINT,
    exercise_after_meal BOOLEAN                  NOT NULL,
    other_meal_between  BOOLEAN                  NOT NULL,
    computed_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_meal_glucose_pairs_rise CHECK ((before_glucose_id IS NULL) = (rise_mg_dl IS NULL))
);

-- 혈당 응답의 pairedMealId (이 혈당을 식후 값으로 쓰는 식사)
CREATE INDEX idx_meal_glucose_pairs_after ON meal_glucose_pairs (after_glucose_id);
