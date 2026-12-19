package com.glucomate.notification.postmeal;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.glucomate.notification.domain.PostMealAlarmState;

/**
 * 식사별 식후 측정 알림 예약 (post_meal_alarm_schedules). 행은 {@link PostMealAlarmScheduleRepository#insertIfAbsent}로
 * 만들고, 잠근 뒤 {@link #apply}로만 바꾼다.
 */
@Entity
@Table(name = "post_meal_alarm_schedules")
class PostMealAlarmSchedule {

	@Id
	@Column(name = "meal_record_id")
	private Long mealRecordId;

	private Long userId;

	private Instant alarmAt;

	private long sequence;

	private Instant updatedAt;

	protected PostMealAlarmSchedule() {
	}

	Long getMealRecordId() {
		return mealRecordId;
	}

	Instant getAlarmAt() {
		return alarmAt;
	}

	PostMealAlarmState state() {
		return new PostMealAlarmState(alarmAt, sequence);
	}

	/** 다음 상태가 지금과 같으면(무시된 이벤트) 수정 시각도 그대로 둔다 */
	void apply(PostMealAlarmState next, Instant now) {
		if (!next.equals(state())) {
			alarmAt = next.alarmAt();
			sequence = next.sequence();
			updatedAt = now;
		}
	}

}
