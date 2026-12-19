package com.glucomate.notification.application;

import java.time.Clock;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 알림 회차 (`glucomate.alarm.scheduler-cron`, 설정값 표 alarm.scheduler-interval-minutes 10분). 테스트에서는 꺼 두고 AlarmService를 직접 부른다 */
@Component
@ConditionalOnProperty(name = "glucomate.scheduling.enabled", havingValue = "true")
class AlarmJobs {

	private final AlarmService alarms;

	private final Clock clock;

	AlarmJobs(AlarmService alarms, Clock clock) {
		this.alarms = alarms;
		this.clock = clock;
	}

	@Scheduled(cron = "${glucomate.alarm.scheduler-cron}", zone = "UTC")
	void run() {
		alarms.runAll(clock.instant());
	}

}
