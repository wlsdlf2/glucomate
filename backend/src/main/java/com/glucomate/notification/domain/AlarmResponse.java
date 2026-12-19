package com.glucomate.notification.domain;

/** 알림 응답 (열람 · 버튼). 자동 빈도 조절에 쓴다 */
public enum AlarmResponse {

	OPENED, ACTION_LOW, ACTION_MEDIUM, ACTION_HIGH, ACTION_TAKEN, ACTION_MISSED, ACTION_SKIPPED_MEAL

}
