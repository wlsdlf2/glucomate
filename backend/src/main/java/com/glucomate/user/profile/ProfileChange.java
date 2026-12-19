package com.glucomate.user.profile;

/**
 * 프로필 수정 요청. null인 항목은 바꾸지 않는다. 목표 범위는 최소 · 최대를 함께 보낸다.
 */
public record ProfileChange(String timezone, TargetRange fastingTarget, TargetRange postMealTarget,
		Integer postMealAlarmMinutes, String theme) {

}
