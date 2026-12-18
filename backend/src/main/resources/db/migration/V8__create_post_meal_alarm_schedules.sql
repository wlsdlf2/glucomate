-- 식후 측정 알림 예약 상태 (notification). 식사당 1행, record가 보낸 PostMealAlarmChanged의 마지막 순번을 남긴다.
-- 취소해도(식사 삭제 포함) 지우지 않는다: 지우면 늦게 도착한 옛 예약 이벤트가 알림을 되살림. 정리는 탈퇴 시 데이터 파기에서.
-- meal_record_id는 record 데이터를 묶지 않도록 외래 키 없이 참조 값으로만 둔다 (docs/decisions.md).

CREATE TABLE post_meal_alarm_schedules
(
    meal_record_id BIGINT PRIMARY KEY,
    user_id        BIGINT                   NOT NULL REFERENCES users (id),
    -- null이면 예약 없음(취소)
    alarm_at       TIMESTAMP WITH TIME ZONE,
    sequence       BIGINT                   NOT NULL,
    updated_at     TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_post_meal_alarm_schedules_user ON post_meal_alarm_schedules (user_id);
