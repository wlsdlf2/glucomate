package com.glucomate.notification.postmeal;

import java.time.Clock;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import com.glucomate.record.PostMealAlarmChanged;

/**
 * record의 {@link PostMealAlarmChanged}를 받아 식사별 예약 상태를 맞춘다 (14번). 시각 계산 · 페어링 · 이미 지났는지는
 * record가 판단하므로 여기서는 순번만 거른다. 실제 발송은 알림 이슈 묶음에서.
 */
@Component
class PostMealAlarmScheduler {

	private final PostMealAlarmScheduleRepository schedules;

	private final Clock clock;

	PostMealAlarmScheduler(PostMealAlarmScheduleRepository schedules, Clock clock) {
		this.schedules = schedules;
		this.clock = clock;
	}

	@ApplicationModuleListener
	void on(PostMealAlarmChanged event) {
		var now = clock.instant();
		schedules.insertIfAbsent(event.mealRecordId(), event.userId(), now);
		var schedule = schedules.findForUpdate(event.mealRecordId()).orElseThrow();
		schedule.apply(schedule.state().receive(event.alarmAt(), event.sequence()), now);
	}

}
