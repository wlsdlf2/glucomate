package com.glucomate.notification.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 한 사용자의 오늘 알림을 고르는 데 필요한 사실.
 *
 * @param mealsEaten 오늘 적은 끼니와 먹은 시각
 * @param sentKeys 오늘 이미 보냈거나 상한으로 건너뛴 알림 키
 * @param sentCount 오늘 보낸 알림 수 (복약 제외, 하루 상한에 셈)
 */
public record AlarmFacts(LocalDate today, ZoneId zone, Routine routine, Set<AlarmType> enabled, boolean fastingRecorded,
		Map<String, Instant> mealsEaten, List<PostMealDue> postMeals, List<MedicationDue> medications,
		List<MissionDue> missions, Set<String> sentKeys, int sentCount) {

	public AlarmFacts {
		enabled = Set.copyOf(enabled);
		mealsEaten = Map.copyOf(mealsEaten);
		postMeals = List.copyOf(postMeals);
		medications = List.copyOf(medications);
		missions = List.copyOf(missions);
		sentKeys = Set.copyOf(sentKeys);
	}

	/** 식후 측정 예약 (식사 기록에 따라 record 이벤트로 잡힌 시각) */
	public record PostMealDue(long mealRecordId, String mealType, Instant alarmAt) {
	}

	/** 오늘 해당하는 복약 시점 */
	public record MedicationDue(long scheduleId, String slot, LocalTime customTime, boolean checked) {
	}

	/** 진행 중인 끼니 실험 */
	public record MissionDue(long missionId, String mealType, boolean performedToday) {
	}

}
