package com.glucomate.user.profile;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 프로필 수정 규칙. Spring · DB에 의존하지 않는다.
 */
public class ProfilePolicy {

	private static final Set<String> UTC_IDS = Set.of("UTC", "Etc/UTC");

	private final ProfileLimits limits;

	public ProfilePolicy(ProfileLimits limits) {
		this.limits = limits;
	}

	/**
	 * 규칙에 맞지 않는 항목 이름. 비어 있으면 저장할 수 있다. 보내지 않은 항목은 검사하지 않는다.
	 */
	public List<String> violations(ProfileChange change) {
		var violations = new ArrayList<String>();
		if (change.timezone() != null && parseZone(change.timezone()).isEmpty()) {
			violations.add("timezone");
		}
		if (change.fastingTarget() != null && !validRange(change.fastingTarget(), true)) {
			violations.add("fastingTarget");
		}
		if (change.postMealTarget() != null && !validRange(change.postMealTarget(), false)) {
			violations.add("postMealTarget");
		}
		var alarm = change.postMealAlarmMinutes();
		if (alarm != null && (alarm < limits.alarmMinMinutes() || alarm > limits.alarmMaxMinutes())) {
			violations.add("postMealAlarmMinutes");
		}
		if (change.theme() != null && Theme.parse(change.theme()).isEmpty()) {
			violations.add("theme");
		}
		return List.copyOf(violations);
	}

	/**
	 * 보낸 항목만 바꾼 새 값. violations가 비어 있을 때만 부른다.
	 */
	public ProfileSettings apply(ProfileSettings current, ProfileChange change) {
		return new ProfileSettings(
				change.timezone() != null ? parseZone(change.timezone()).orElseThrow() : current.timezone(),
				change.fastingTarget() != null ? change.fastingTarget() : current.fastingTarget(),
				change.postMealTarget() != null ? change.postMealTarget() : current.postMealTarget(),
				change.postMealAlarmMinutes() != null ? change.postMealAlarmMinutes() : current.postMealAlarmMinutes(),
				change.theme() != null ? Theme.parse(change.theme()).orElseThrow() : current.theme());
	}

	/**
	 * IANA 지역 ID만 받는다. "+09:00" · "GMT+9" · "Etc/GMT-9"처럼 고정 오프셋인 값은 서머타임 규칙이 없어 거부한다.
	 * UTC는 기기에서 사용자가 고른 설정이라 받는다.
	 */
	private static Optional<ZoneId> parseZone(String value) {
		try {
			var zone = ZoneId.of(value);
			if (UTC_IDS.contains(zone.getId())) {
				return Optional.of(zone);
			}
			return zone.normalized() instanceof ZoneOffset ? Optional.empty() : Optional.of(zone);
		}
		catch (DateTimeException ex) {
			return Optional.empty();
		}
	}

	/**
	 * 값은 혈당 입력 범위 안, 최소 < 최대. 공복 목표는 최소가 필요하고 식후 목표는 비워 둘 수 있다.
	 */
	private boolean validRange(TargetRange range, boolean minRequired) {
		if (range.max() == null || !inGlucoseRange(range.max())) {
			return false;
		}
		if (range.min() == null) {
			return !minRequired;
		}
		return inGlucoseRange(range.min()) && range.min() < range.max();
	}

	private boolean inGlucoseRange(int value) {
		return value >= limits.glucoseMin() && value <= limits.glucoseMax();
	}

}
