package com.glucomate.notification.postmeal;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 식후 측정 예약 읽기 (발송 스케줄러용) */
@Component
public class PostMealAlarms {

	private final PostMealAlarmScheduleRepository schedules;

	PostMealAlarms(PostMealAlarmScheduleRepository schedules) {
		this.schedules = schedules;
	}

	/** 예약 시각이 (from, to]인 것 (취소된 예약은 시각이 null이라 빠짐) */
	@Transactional(readOnly = true)
	public List<Due> due(long userId, Instant from, Instant to) {
		return schedules.findDue(userId, from, to)
			.stream()
			.map(s -> new Due(s.getMealRecordId(), s.getAlarmAt()))
			.toList();
	}

	public record Due(long mealRecordId, Instant alarmAt) {
	}

}
