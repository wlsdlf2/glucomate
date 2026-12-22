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
 * @param measureFrequency 평소 측정 빈도 (LESS_THAN_DAILY · DAILY_1_2 · DAILY_3_PLUS · CGM)
 * @param primaryMeasure 하루 1회 미만일 때 주로 재는 쪽 (FASTING · POST_MEAL, null = 고르지 않음)
 * @param daysSinceRecord 마지막 기록(없으면 가입) 날부터 오늘까지 일 수
 * @param frequencies 줄어든 알림 빈도 (빈도 조절 키별, 없으면 FULL)
 * @param mealsEaten 오늘 적은 끼니와 먹은 시각
 * @param medicationsYesterday 어제 해당한 복약 시점 (자정 직전 · 자정을 넘는 취침 시각의 알림)
 * @param sentKeys 오늘 이미 보냈거나 상한으로 건너뛴 알림 키
 * @param sentCount 오늘 보낸 알림 수 (복약 제외, 하루 상한에 셈)
 */
public record AlarmFacts(LocalDate today, ZoneId zone, Routine routine, Set<AlarmType> enabled,
		String measureFrequency, String primaryMeasure, int daysSinceRecord, Map<String, Frequency> frequencies, boolean fastingRecorded,
		Map<String, Instant> mealsEaten, List<PostMealDue> postMeals, List<MedicationDue> medications,
		List<MedicationDue> medicationsYesterday,
		List<MissionDue> missions, Set<String> sentKeys, int sentCount) {

	public AlarmFacts {
		enabled = Set.copyOf(enabled);
		frequencies = Map.copyOf(frequencies);
		mealsEaten = Map.copyOf(mealsEaten);
		postMeals = List.copyOf(postMeals);
		medications = List.copyOf(medications);
		medicationsYesterday = List.copyOf(medicationsYesterday);
		missions = List.copyOf(missions);
		sentKeys = Set.copyOf(sentKeys);
	}

	/** 줄어든 빈도와 줄인(바꾼) 날 */
	public record Frequency(FrequencyLevel level, LocalDate adjustedOn) {
	}

	/** 식후 측정 예약 (식사 기록에 따라 record 이벤트로 잡힌 시각) */
	public record PostMealDue(long mealRecordId, String mealType, Instant alarmAt) {
	}

	/**
	 * 그날 해당하는 복약 시점.
	 *
	 * @param slotLabel 시점 이름 (알림 문구에 약 이름 대신)
	 */
	public record MedicationDue(long scheduleId, String slot, String slotLabel, LocalTime customTime,
			boolean checked) {

		public MedicationDue(long scheduleId, String slot, LocalTime customTime, boolean checked) {
			this(scheduleId, slot, null, customTime, checked);
		}

	}

	/** 진행 중인 끼니 실험 */
	public record MissionDue(long missionId, String mealType, boolean performedToday) {
	}

}
