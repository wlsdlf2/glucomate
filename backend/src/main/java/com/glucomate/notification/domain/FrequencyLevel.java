package com.glucomate.notification.domain;

/**
 * 자동 빈도 조절 단계 (기능 명세 F-07, ERD frequency_level). 같은 알림이 연속 `alarm.ignore-streak`회 무응답이면 한 단계 줄이고, 응답하면 한
 * 단계씩 복구한다. 복약 · 다시 시작 알림은 조절하지 않는다.
 */
public enum FrequencyLevel {

	/** 매번 */
	FULL,
	/** 줄인 날부터 이틀에 한 번 (`alarm.reduced.half-every-days`) */
	HALF,
	/** 줄인 날부터 7일에 한 번 (`alarm.reduced.weekly-every-days`) */
	WEEKLY;

	public FrequencyLevel afterIgnored(int ignoredInARow, int ignoreStreak) {
		if (ignoredInARow < ignoreStreak || this == WEEKLY) {
			return this;
		}
		return values()[ordinal() + 1];
	}

	public FrequencyLevel afterAnswered() {
		return this == FULL ? FULL : values()[ordinal() - 1];
	}

	/** 빈도 조절 단위. 끼니 확인은 끼니별, 복약 · 다시 시작 알림은 null(조절하지 않음) */
	public static String keyOf(AlarmType type, String mealType) {
		return switch (type) {
			case MEDICATION, REENGAGE -> null;
			case MEAL_CHECK -> "MEAL_CHECK:" + mealType;
			default -> type.name();
		};
	}

}
