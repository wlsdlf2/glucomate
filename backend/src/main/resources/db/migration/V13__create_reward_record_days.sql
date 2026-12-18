-- 주간 목표용: 사용자가 기록한 날 (사용자 현지 날짜). 보상이 없는 기록(간식 · 공복이 아닌 혈당)도 센다. 몰아 적은 기록은 넣지 않는다
CREATE TABLE reward_record_days
(
    user_id    BIGINT NOT NULL REFERENCES users (id),
    local_date DATE   NOT NULL,
    PRIMARY KEY (user_id, local_date)
);
