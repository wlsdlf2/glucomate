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

	PostMealAlarmState state() {
		return new PostMealAlarmState(alarmAt, sequence);
	}

	/** 바뀌었으면 true */
	boolean apply(PostMealAlarmState next, Instant now) {
		if (next.equals(state())) {
			return false;
		}
		alarmAt = next.alarmAt();
		sequence = next.sequence();
		updatedAt = now;
		return true;
	}

}
