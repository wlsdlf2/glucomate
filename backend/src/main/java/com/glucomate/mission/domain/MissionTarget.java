package com.glucomate.mission.domain;

import java.util.Objects;

/**
 * 실험의 대상.
 *
 * @param mealType 대상 끼니, 없으면 아침 · 점심 · 저녁 모두 (M-07은 저녁)
 * @param key 대상 구분: 메뉴(M-03 "MENU:7"), 시간대(M-05 "AFTERNOON"), 저녁 실험 종류(M-07 "DINNER_TIME" ·
 * "DINNER_CARBS"), 없으면 null
 * @param label 화면에 쓰는 대상 이름 (메뉴 이름 · 시간대 이름), 없으면 null
 * @param slot M-05의 시간 범위, 나머지는 null
 */
public record MissionTarget(MissionTemplate template, MealKind mealType, String key, String label, HourRange slot) {

	public static final String MENU_PREFIX = "MENU:";

	public static final String DINNER_TIME = "DINNER_TIME";

	public static final String DINNER_CARBS = "DINNER_CARBS";

	public MissionTarget {
		Objects.requireNonNull(template);
	}

	/** 같은 실험인지 (템플릿 · 끼니 · 대상). 이름은 바뀔 수 있어 보지 않는다 */
	public boolean sameAs(MissionTarget other) {
		return template == other.template && mealType == other.mealType && Objects.equals(key, other.key);
	}

	/** M-03 대상 메뉴 id, 없으면 null */
	public Long menuId() {
		if (key == null || !key.startsWith(MENU_PREFIX)) {
			return null;
		}
		return Long.valueOf(key.substring(MENU_PREFIX.length()));
	}

	/** 끼니가 이 실험의 대상인지: 정한 끼니가 있으면 그 끼니, 없으면 간식만 뺀다 */
	public boolean coversMeal(MealKind type) {
		return mealType == null ? type.main() : mealType == type;
	}

}
