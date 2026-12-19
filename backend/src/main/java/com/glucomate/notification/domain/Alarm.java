package com.glucomate.notification.domain;

import java.time.Instant;

/**
 * 보낼 알림 하나.
 *
 * @param key 같은 날 같은 알림을 한 번만 보내기 위한 키
 * @param slot 복약 시점 (복약 알림)
 * @param slotLabel 복약 시점 이름 (알림 문구)
 * @param gapStage 기록 공백 단계 (다시 시작 알림)
 */
public record Alarm(AlarmType type, String key, Instant dueAt, String mealType, Long mealRecordId, Long scheduleId,
		String slot, String slotLabel, RecordGap.Stage gapStage) {

	/** 같은 회차에서 먼저 보낼 순서 (작을수록 먼저, 기능 명세 F-07 자동 빈도 조절) */
	public int priority() {
		return switch (type) {
			case MEDICATION -> 0;
			case FASTING, POST_MEAL -> 1;
			case MEAL_CHECK -> 2;
			case MISSION -> 3;
			case INSIGHT -> 4;
			case REENGAGE -> 5;
			default -> 6;
		};
	}

}
