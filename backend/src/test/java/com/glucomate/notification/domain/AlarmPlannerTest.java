package com.glucomate.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AlarmPlannerTest {

	static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

	static final LocalDate TODAY = LocalDate.of(2026, 12, 16);

	static final AlarmSettings SETTINGS = new AlarmSettings(60, 30, LocalTime.of(22, 0), LocalTime.of(8, 0), 4, 30, 30, 30,
			Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
			Map.of("BREAKFAST", LocalTime.of(8, 0), "LUNCH", LocalTime.of(12, 30), "DINNER", LocalTime.of(19, 0)));

	static final FrequencyRules RULES = new FrequencyRules(5, Duration.ofHours(24), 2, 7);

	/** 기상 07:00 · 공복 07:30 · 아침 08:00 · 점심 12:30 · 저녁 19:00 · 취침 23:00, 대상 끼니 저녁 */
	static final Routine ROUTINE = new Routine(LocalTime.of(7, 0), LocalTime.of(7, 30), LocalTime.of(8, 0),
			LocalTime.of(12, 30), LocalTime.of(19, 0), LocalTime.of(23, 0), Set.of("DINNER"));

	static final RecordGap GAP = new RecordGap(3, 8, 29, 7);

	final AlarmPlanner planner = new AlarmPlanner(SETTINGS, GAP, RULES);

	static Instant at(int hour, int minute) {
		return at(TODAY, hour, minute);
	}

	static Instant at(LocalDate date, int hour, int minute) {
		return LocalDateTime.of(date, LocalTime.of(hour, minute)).atZone(SEOUL).toInstant();
	}

	/** 사실 묶음 빌더: 기본은 아무 기록 · 알림 없음, 모든 유형 켬 */
	static class Facts {

		LocalDate today = TODAY;

		Routine routine = ROUTINE;

		String measureFrequency = "DAILY_1_2";

		/** 하루 1회 미만일 때 주로 재는 쪽 (FASTING · POST_MEAL, null = 고르지 않음) */
		String primaryMeasure;

		int daysSinceRecord;

		Map<String, AlarmFacts.Frequency> frequencies = new HashMap<>();

		Set<AlarmType> enabled = EnumSet.allOf(AlarmType.class);

		boolean fastingRecorded;

		Map<String, Instant> meals = new HashMap<>();

		List<AlarmFacts.PostMealDue> postMeals = new ArrayList<>();

		List<AlarmFacts.MedicationDue> medications = new ArrayList<>();

		/** 어제 해당한 복약 (자정을 넘는 알림) */
		List<AlarmFacts.MedicationDue> medicationsYesterday = new ArrayList<>();

		List<AlarmFacts.MissionDue> missions = new ArrayList<>();

		Set<String> sentKeys = new HashSet<>();

		int sentCount;

		AlarmFacts build() {
			return new AlarmFacts(today, SEOUL, routine, enabled, measureFrequency, primaryMeasure, daysSinceRecord,
					frequencies,
					fastingRecorded, meals, postMeals, medications, medicationsYesterday, missions, sentKeys, sentCount);
		}

	}

	List<String> sent(Facts facts, Instant now) {
		return planner.plan(facts.build(), now).send().stream().map(Alarm::key).toList();
	}

	@Nested
	class Fasting {

		@Test
		@DisplayName("공복 측정 시각이 지나면 공복 알림, 오늘 공복 기록이 있으면 없음")
		void fasting() {
			var facts = new Facts();
			assertThat(sent(facts, at(7, 29))).isEmpty();
			assertThat(sent(facts, at(7, 30))).containsExactly("FASTING:2026-12-16");

			facts.fastingRecorded = true;
			assertThat(sent(facts, at(7, 30))).isEmpty();
		}

		@ParameterizedTest(name = "예정 {0}분 뒤 → {1}")
		@CsvSource({ "29, true", "30, false" })
		@DisplayName("예정 시각에서 30분 안에만 보낸다 (서버가 멈췄다 켜져도 오래된 알림을 몰아 보내지 않게)")
		void window(int minutesLate, boolean sends) {
			assertThat(sent(new Facts(), at(7, 30).plusSeconds(minutesLate * 60L))).hasSize(sends ? 1 : 0);
		}

		@Test
		@DisplayName("오늘 이미 보낸 알림은 다시 보내지 않고, 끈 유형도 보내지 않는다")
		void dedupAndDisabled() {
			var facts = new Facts();
			facts.sentKeys.add("FASTING:2026-12-16");
			assertThat(sent(facts, at(7, 40))).isEmpty();

			var off = new Facts();
			off.enabled = EnumSet.complementOf(EnumSet.of(AlarmType.FASTING));
			assertThat(sent(off, at(7, 40))).isEmpty();
		}

	}

	@Nested
	class MealCheck {

		@ParameterizedTest(name = "저녁 시각 + {0}분 → {1}")
		@CsvSource({ "59, false", "60, true" })
		@DisplayName("대상 끼니 시각 + 60분까지 기록이 없으면 끼니 확인")
		void delay(int minutes, boolean sends) {
			assertThat(sent(new Facts(), at(19, 0).plusSeconds(minutes * 60L)))
				.isEqualTo(sends ? List.of("MEAL_CHECK:DINNER:2026-12-16") : List.of());
		}

		@Test
		@DisplayName("오늘 그 끼니를 적었거나 대상 끼니가 아니면 없음")
		void recordedOrNotTarget() {
			var facts = new Facts();
			facts.meals.put("DINNER", at(19, 10));
			assertThat(sent(facts, at(20, 0))).isEmpty();

			assertThat(sent(new Facts(), at(13, 30))).isEmpty();
		}

		@ParameterizedTest(name = "끼니 확인 {0} → {1}")
		@CsvSource({ "20:59, true", "21:00, false", "06:59, false", "07:00, true" })
		@DisplayName("방해 금지(22:00 ~ 08:00)에는 끼니 확인을 보내지 않는다")
		void quietHours(LocalTime dinner, boolean sends) {
			var facts = new Facts();
			facts.fastingRecorded = true;
			facts.routine = new Routine(ROUTINE.wake(), ROUTINE.fasting(), ROUTINE.breakfast(), ROUTINE.lunch(), dinner,
					ROUTINE.bed(), Set.of("DINNER"));
			var due = LocalDateTime.of(TODAY, dinner).plusMinutes(60).atZone(SEOUL).toInstant();

			assertThat(sent(facts, due)).hasSize(sends ? 1 : 0);
		}

	}

	@Nested
	class PostMeal {

		@Test
		@DisplayName("식후 측정은 예약 시각에, 방해 금지 시간에도 보낸다 (사용자가 정한 시각)")
		void postMeal() {
			var facts = new Facts();
			facts.postMeals.add(new AlarmFacts.PostMealDue(77, "DINNER", at(22, 30)));

			assertThat(sent(facts, at(22, 29))).isEmpty();
			var plan = planner.plan(facts.build(), at(22, 30));
			assertThat(plan.send()).singleElement().satisfies(a -> {
				assertThat(a.key()).isEqualTo("POST_MEAL:77");
				assertThat(a.mealRecordId()).isEqualTo(77L);
			});
		}

	}

	@Nested
	class Medication {

		@ParameterizedTest(name = "{0} → {1}")
		@CsvSource({ "WAKE_UP, 07:00", "BEFORE_BREAKFAST, 07:30", "AFTER_BREAKFAST, 08:30", "AFTER_LUNCH, 13:00",
				"BEFORE_DINNER, 18:30", "AFTER_DINNER, 19:30", "BEDTIME, 23:00" })
		@DisplayName("복약 시각: 기상 · 취침 시각, 식전은 끼니 − 30분, 식후는 끼니 + 30분 (끼니를 안 적었을 때)")
		void slotTimes(String slot, LocalTime expected) {
			var facts = new Facts();
			// 07:30 공복 알림과 겹치지 않게
			facts.fastingRecorded = true;
			facts.medications.add(new AlarmFacts.MedicationDue(5, slot, null, false));
			var due = LocalDateTime.of(TODAY, expected).atZone(SEOUL).toInstant();

			assertThat(sent(facts, due.minusSeconds(60))).isEmpty();
			assertThat(sent(facts, due)).containsExactly("MEDICATION:5:2026-12-16");
		}

		@Test
		@DisplayName("식후 시점은 그 끼니를 적었으면 먹은 시각 + 30분, 직접 시각은 그 시각")
		void afterRecordedMealAndCustom() {
			var facts = new Facts();
			facts.meals.put("LUNCH", at(11, 50));
			facts.medications.add(new AlarmFacts.MedicationDue(6, "AFTER_LUNCH", null, false));
			facts.medications.add(new AlarmFacts.MedicationDue(7, "CUSTOM", LocalTime.of(12, 20), false));

			assertThat(sent(facts, at(12, 20))).containsExactlyInAnyOrder("MEDICATION:6:2026-12-16",
					"MEDICATION:7:2026-12-16");
		}

		@Test
		@DisplayName("자정 직전 시점은 다음 날 첫 회차에도 보낸다 (어제 몫, 어제 날짜 키)")
		void nearMidnight() {
			var facts = new Facts();
			facts.fastingRecorded = true;
			facts.routine = new Routine(ROUTINE.wake(), ROUTINE.fasting(), ROUTINE.breakfast(), ROUTINE.lunch(),
					ROUTINE.dinner(), LocalTime.of(23, 55), Set.of("DINNER"));
			facts.medicationsYesterday.add(new AlarmFacts.MedicationDue(5, "BEDTIME", "취침 전", null, false));

			assertThat(sent(facts, at(0, 5))).containsExactly("MEDICATION:5:2026-12-15");
		}

		@Test
		@DisplayName("취침 시각이 기상 시각보다 이르면(자정 넘김) 그날 밤, 곧 다음 날 그 시각에 보낸다")
		void bedAfterMidnight() {
			var facts = new Facts();
			facts.fastingRecorded = true;
			facts.routine = new Routine(ROUTINE.wake(), ROUTINE.fasting(), ROUTINE.breakfast(), ROUTINE.lunch(),
					ROUTINE.dinner(), LocalTime.of(0, 30), Set.of("DINNER"));
			facts.medications.add(new AlarmFacts.MedicationDue(5, "BEDTIME", "취침 전", null, false));
			facts.medicationsYesterday.add(new AlarmFacts.MedicationDue(5, "BEDTIME", "취침 전", null, false));

			// 오늘 00:30은 어제 밤 몫
			assertThat(sent(facts, at(0, 30))).containsExactly("MEDICATION:5:2026-12-15");
			assertThat(planner.plan(facts.build(), at(0, 30)).send()).singleElement()
				.satisfies(a -> assertThat(a.slotLabel()).isEqualTo("취침 전"));
		}

		@Test
		@DisplayName("이미 체크한 시점은 보내지 않는다")
		void checked() {
			var facts = new Facts();
			facts.medications.add(new AlarmFacts.MedicationDue(5, "BEDTIME", null, true));

			assertThat(sent(facts, at(23, 0))).isEmpty();
		}

	}

	@Nested
	class Mission {

		@Test
		@DisplayName("대상 끼니가 아침 · 점심 · 저녁이 아니면(간식 등) 실험 알림을 만들지 않고 다른 알림은 그대로")
		void snack() {
			var facts = new Facts();
			facts.missions.add(new AlarmFacts.MissionDue(11, "SNACK", false));

			assertThat(sent(facts, at(7, 30))).containsExactly("FASTING:2026-12-16");
		}

		@Test
		@DisplayName("진행 중 실험의 대상 끼니 시각 − 30분, 오늘 이미 했으면 없음")
		void mission() {
			var facts = new Facts();
			facts.missions.add(new AlarmFacts.MissionDue(11, "DINNER", false));
			assertThat(sent(facts, at(18, 30))).containsExactly("MISSION:11:2026-12-16");

			var done = new Facts();
			done.missions.add(new AlarmFacts.MissionDue(11, "DINNER", true));
			assertThat(sent(done, at(18, 30))).isEmpty();
		}

	}

	@Nested
	class Cap {

		@ParameterizedTest(name = "오늘 {0}번 보냈으면 → 보냄 {1}")
		@CsvSource({ "3, 1", "4, 0" })
		@DisplayName("하루 4번 넘게 보내지 않고 넘친 것은 SKIPPED_BY_CAP")
		void cap(int alreadySent, int sends) {
			var facts = new Facts();
			facts.sentCount = alreadySent;

			var plan = planner.plan(facts.build(), at(7, 30));

			assertThat(plan.send()).hasSize(sends);
			assertThat(plan.skipped()).hasSize(1 - sends);
		}

		@Test
		@DisplayName("복약은 상한에 세지 않고 넘어도 보내며, 같은 회차에서는 우선순위 순(복약 > 공복 · 식후 > 끼니 확인 > 실험)")
		void priority() {
			var facts = new Facts();
			facts.sentCount = 3;
			facts.routine = new Routine(ROUTINE.wake(), ROUTINE.fasting(), ROUTINE.breakfast(), ROUTINE.lunch(),
					LocalTime.of(19, 0), ROUTINE.bed(), Set.of("DINNER"));
			facts.medications.add(new AlarmFacts.MedicationDue(5, "CUSTOM", LocalTime.of(20, 0), false));
			facts.postMeals.add(new AlarmFacts.PostMealDue(77, "DINNER", at(20, 0)));
			facts.missions.add(new AlarmFacts.MissionDue(11, "DINNER", false));

			var plan = planner.plan(facts.build(), at(20, 0));

			assertThat(plan.send().stream().map(Alarm::key)).containsExactly("MEDICATION:5:2026-12-16", "POST_MEAL:77");
			assertThat(plan.skipped().stream().map(Alarm::key)).containsExactly("MEAL_CHECK:DINNER:2026-12-16");
		}

	}

	@Nested
	@DisplayName("측정 빈도 맞춤")
	class MeasureFrequency {

		/** 2026-12-16은 수요일 */
		static final LocalDate THURSDAY = LocalDate.of(2026, 12, 17);

		@Test
		@DisplayName("하루 1회 미만이면 공복 알림은 월 · 수 · 금에만")
		void lessThanDailyFasting() {
			var wednesday = new Facts();
			wednesday.measureFrequency = "LESS_THAN_DAILY";
			assertThat(sent(wednesday, at(7, 30))).containsExactly("FASTING:2026-12-16");

			var thursday = new Facts();
			thursday.measureFrequency = "LESS_THAN_DAILY";
			thursday.today = THURSDAY;
			assertThat(sent(thursday, at(THURSDAY, 7, 30))).isEmpty();
		}

		@Test
		@DisplayName("하루 3회 미만이면 끼니 확인 · 식후 알림은 대표 끼니 하나(고른 끼니 중 가장 늦은 끼니)만")
		void oneMeal() {
			var facts = new Facts();
			facts.fastingRecorded = true;
			facts.routine = new Routine(ROUTINE.wake(), ROUTINE.fasting(), ROUTINE.breakfast(), ROUTINE.lunch(),
					ROUTINE.dinner(), ROUTINE.bed(), Set.of("LUNCH", "DINNER"));
			facts.postMeals.add(new AlarmFacts.PostMealDue(70, "LUNCH", at(13, 30)));

			assertThat(sent(facts, at(13, 30))).isEmpty();
			assertThat(sent(facts, at(20, 0))).containsExactly("MEAL_CHECK:DINNER:2026-12-16");
		}

		@ParameterizedTest(name = "{0}")
		@CsvSource({ "DAILY_3_PLUS", "CGM" })
		@DisplayName("하루 3회 이상 · CGM이면 끼니 확인은 모든 끼니, 식후 알림은 기록한 모든 끼니")
		void allMeals(String frequency) {
			var facts = new Facts();
			facts.measureFrequency = frequency;
			facts.fastingRecorded = true;
			facts.postMeals.add(new AlarmFacts.PostMealDue(70, "LUNCH", at(13, 30)));

			assertThat(sent(facts, at(9, 0))).containsExactly("MEAL_CHECK:BREAKFAST:2026-12-16");
			assertThat(sent(facts, at(13, 30))).containsExactlyInAnyOrder("MEAL_CHECK:LUNCH:2026-12-16", "POST_MEAL:70");
		}

	}

	@Nested
	@DisplayName("안 먹는 끼니 · 주로 재는 쪽")
	class Onboarding {

		static final Routine NO_BREAKFAST = new Routine(ROUTINE.wake(), ROUTINE.fasting(), null, ROUTINE.lunch(),
				ROUTINE.dinner(), ROUTINE.bed(), Set.of("DINNER"));

		@Test
		@DisplayName("안 먹는 끼니는 끼니 확인을 만들지 않는다 (모든 끼니 대상이어도)")
		void skippedMeal() {
			var facts = new Facts();
			facts.fastingRecorded = true;
			facts.measureFrequency = "DAILY_3_PLUS";
			facts.routine = NO_BREAKFAST;

			assertThat(sent(facts, at(9, 0))).isEmpty();
			assertThat(sent(facts, at(13, 30))).containsExactly("MEAL_CHECK:LUNCH:2026-12-16");
		}

		@Test
		@DisplayName("안 먹는 끼니 앞뒤 복약은 기본 끼니 시각(아침 08:00)으로")
		void medicationOnSkippedMeal() {
			var facts = new Facts();
			facts.fastingRecorded = true;
			facts.routine = NO_BREAKFAST;
			facts.medications.add(new AlarmFacts.MedicationDue(5, "AFTER_BREAKFAST", null, false));

			assertThat(sent(facts, at(8, 30))).containsExactly("MEDICATION:5:2026-12-16");
		}

		@Test
		@DisplayName("하루 1회 미만에 공복을 주로 재면 식후 알림 없이, 식후를 주로 재면 공복 알림 없이")
		void primaryMeasure() {
			var fasting = new Facts();
			fasting.measureFrequency = "LESS_THAN_DAILY";
			fasting.primaryMeasure = "FASTING";
			fasting.postMeals.add(new AlarmFacts.PostMealDue(70, "DINNER", at(7, 30)));
			assertThat(sent(fasting, at(7, 30))).containsExactly("FASTING:2026-12-16");

			var postMeal = new Facts();
			postMeal.measureFrequency = "LESS_THAN_DAILY";
			postMeal.primaryMeasure = "POST_MEAL";
			postMeal.postMeals.add(new AlarmFacts.PostMealDue(70, "DINNER", at(7, 30)));
			assertThat(sent(postMeal, at(7, 30))).containsExactly("POST_MEAL:70");
		}

	}

	@Nested
	@DisplayName("기록 공백")
	class Gap {

		@Test
		@DisplayName("2일까지는 평소 알림")
		void normal() {
			var facts = new Facts();
			facts.daysSinceRecord = 2;

			assertThat(sent(facts, at(7, 30))).containsExactly("FASTING:2026-12-16");
		}

		@Test
		@DisplayName("3~7일은 평소 알림 대신 저녁 시각에 기록 상기 하루 1번, 복약은 그대로")
		void dailyNudge() {
			var facts = new Facts();
			facts.daysSinceRecord = 3;
			facts.medications.add(new AlarmFacts.MedicationDue(5, "WAKE_UP", null, false));
			facts.missions.add(new AlarmFacts.MissionDue(11, "DINNER", false));

			assertThat(sent(facts, at(7, 0))).containsExactly("MEDICATION:5:2026-12-16");
			assertThat(sent(facts, at(7, 30))).isEmpty();
			assertThat(sent(facts, at(18, 30))).isEmpty();
			var plan = planner.plan(facts.build(), at(19, 0));
			assertThat(plan.send()).singleElement().satisfies(a -> {
				assertThat(a.key()).isEqualTo("REENGAGE:2026-12-16");
				assertThat(a.gapStage()).isEqualTo(RecordGap.Stage.DAILY_NUDGE);
			});
			assertThat(sent(facts, at(20, 0))).isEmpty();
		}

		@ParameterizedTest(name = "{0}일째 → {1}")
		@CsvSource({ "8, 1", "9, 0", "15, 1" })
		@DisplayName("8~28일은 주 1번만 상기")
		void weeklyNudge(int days, int count) {
			var facts = new Facts();
			facts.daysSinceRecord = days;

			assertThat(sent(facts, at(19, 0))).hasSize(count);
		}

		@Test
		@DisplayName("복약 말고 켜 둔 알림이 하나도 없으면 다시 시작 알림도 보내지 않는다, 하나라도 켜져 있으면 보낸다")
		void allOff() {
			var facts = new Facts();
			facts.daysSinceRecord = 3;

			facts.enabled = EnumSet.of(AlarmType.MEDICATION);
			assertThat(sent(facts, at(19, 0))).isEmpty();

			facts.enabled = EnumSet.of(AlarmType.MEDICATION, AlarmType.FASTING);
			assertThat(sent(facts, at(19, 0))).containsExactly("REENGAGE:2026-12-16");
		}

		@Test
		@DisplayName("29일부터는 복약 말고는 보내지 않는다")
		void paused() {
			var facts = new Facts();
			facts.daysSinceRecord = 29;
			facts.medications.add(new AlarmFacts.MedicationDue(5, "CUSTOM", LocalTime.of(19, 0), false));

			assertThat(sent(facts, at(19, 0))).containsExactly("MEDICATION:5:2026-12-16");
		}

	}

	@Nested
	@DisplayName("자동 빈도 조절")
	class Frequency {

		@Test
		@DisplayName("절반으로 줄인 알림은 줄인 날부터 이틀에 한 번, 끼니 확인은 끼니별로")
		void half() {
			var facts = new Facts();
			facts.fastingRecorded = true;
			facts.measureFrequency = "DAILY_3_PLUS";
			facts.frequencies.put("MEAL_CHECK:BREAKFAST", new AlarmFacts.Frequency(FrequencyLevel.HALF, TODAY.minusDays(1)));

			assertThat(sent(facts, at(9, 0))).isEmpty();
			assertThat(sent(facts, at(13, 30))).containsExactly("MEAL_CHECK:LUNCH:2026-12-16");
		}

		@Test
		@DisplayName("복약은 빈도를 줄이지 않는다")
		void medication() {
			var facts = new Facts();
			facts.medications.add(new AlarmFacts.MedicationDue(5, "WAKE_UP", null, false));
			facts.frequencies.put("MEDICATION", new AlarmFacts.Frequency(FrequencyLevel.WEEKLY, TODAY.minusDays(1)));

			assertThat(sent(facts, at(7, 0))).containsExactly("MEDICATION:5:2026-12-16");
		}

	}

	@Test
	@DisplayName("설정값이 맞지 않으면 시작하지 않는다")
	void settings() {
		org.assertj.core.api.Assertions
			.assertThatThrownBy(() -> new AlarmSettings(0, 30, LocalTime.of(22, 0), LocalTime.of(8, 0), 4, 30, 30, 30,
					Set.of(DayOfWeek.MONDAY), SETTINGS.defaultMealTimes()))
			.isInstanceOf(IllegalArgumentException.class);
	}

}
