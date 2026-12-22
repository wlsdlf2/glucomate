package com.glucomate.notification.domain;

import java.time.LocalTime;

/**
 * 알림 설정 (`glucomate.alarm.*`, 설정값 표 4절).
 *
 * @param mealCheckDelayMinutes 끼니 시각 + 이만큼까지 기록이 없으면 끼니 확인
 * @param sendWindowMinutes 예정 시각에서 이만큼 안에만 보냄
 * @param quietStart 방해 금지 시작 (끼니 확인 · 실험 알림)
 * @param quietEnd 방해 금지 끝
 * @param dailyCap 하루 상한 (복약 제외)
 * @param medicationBeforeMealMinutes 식전 복약 = 끼니 시각 − 이만큼
 * @param medicationAfterMealMinutes 식후 복약 = 먹은(없으면 끼니) 시각 + 이만큼
 */
public record AlarmSettings(int mealCheckDelayMinutes, int sendWindowMinutes, LocalTime quietStart,
		LocalTime quietEnd, int dailyCap, int medicationBeforeMealMinutes, int medicationAfterMealMinutes) {

	public AlarmSettings {
		if (mealCheckDelayMinutes < 1 || sendWindowMinutes < 1 || dailyCap < 1 || medicationBeforeMealMinutes < 0
				|| medicationAfterMealMinutes < 0 || quietStart == null || quietEnd == null) {
			throw new IllegalArgumentException("invalid alarm settings");
		}
	}

	/** 방해 금지 시간인지 (자정을 넘는 구간도) */
	public boolean quiet(LocalTime time) {
		return quietStart.isAfter(quietEnd) ? !time.isBefore(quietStart) || time.isBefore(quietEnd)
				: !time.isBefore(quietStart) && time.isBefore(quietEnd);
	}

}
