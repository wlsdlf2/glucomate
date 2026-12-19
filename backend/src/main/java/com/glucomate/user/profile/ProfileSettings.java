package com.glucomate.user.profile;

import java.time.ZoneId;

/**
 * 저장된 프로필 값.
 */
public record ProfileSettings(ZoneId timezone, TargetRange fastingTarget, TargetRange postMealTarget,
		int postMealAlarmMinutes, Theme theme) {

}
