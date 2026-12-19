package com.glucomate.record.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.glucomate.record.MealPaired;
import com.glucomate.record.PostMealAlarmChanged;
import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestClock;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

/**
 * 식사-혈당 자동 페어링 연결 (12번). 혈당 · 식사 · 운동을 만들고 고치고 지우면 요청 안에서 영향받는 식사의 짝을 다시
 * 계산해 meal_glucose_pairs에 저장한다. 시각은 모두 서울 기준, 지금은 2026-12-16 15:00.
 */
@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
@DisplayName("식사-혈당 자동 페어링")
class MealGlucosePairingIntegrationTest {

	/** 서울 2026-12-16 15:00 */
	static final Instant NOW = Instant.parse("2026-12-16T06:00:00Z");

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	ApplicationEvents events;

	@Autowired
	TestClock clock;

	String access;

	@BeforeEach
	void setUp() throws Exception {
		clock.setInstant(NOW);
		access = new TestUsers(mockMvc).consented();
	}

	@Nested
	@DisplayName("완료 기준")
	class Done {

		@Test
		@DisplayName("점심 2시간 뒤 혈당을 기록하면 점심과 자동으로 묶이고 응답에 pairedMealId가 담긴다")
		void pairedAutomatically() throws Exception {
			long lunch = meal("LUNCH", at("12:00"));

			var response = createGlucose(160, at("14:00"), "AFTER_MEAL").andExpect(status().isCreated())
				.andExpect(jsonPath("$.pairedMealId").value(lunch));
			long glucose = idOf(response);

			var pair = pairOf(lunch).orElseThrow();
			assertThat(pair.get("after_glucose_id")).isEqualTo(glucose);
			assertThat(pair.get("before_glucose_id")).isNull();
			assertThat(pair.get("rise_mg_dl")).isNull();
		}

		@Test
		@DisplayName("짝이 없던 식사(혈당 180분 전)의 시각을 2시간 전으로 고치면 묶인다")
		void pairedAfterEatenAtFixed() throws Exception {
			long lunch = meal("LUNCH", at("11:00"));
			long glucose = glucose(160, at("14:00"), "OTHER");
			assertThat(pairOf(lunch)).isEmpty();

			updateMeal(lunch, 0, "LUNCH", at("12:00")).andExpect(status().isOk());

			assertThat(pairOf(lunch)).map(pair -> pair.get("after_glucose_id")).contains(glucose);
		}

		@Test
		@DisplayName("식사 시각을 고치면 새 시각에서 120분에 더 가까운 혈당과 다시 묶인다")
		void repairedAfterEatenAtFixed() throws Exception {
			long lunch = meal("LUNCH", at("12:00"));
			long first = glucose(160, at("14:00"), "OTHER");
			long second = glucose(150, at("14:40"), "OTHER");
			assertThat(pairOf(lunch)).map(pair -> pair.get("after_glucose_id")).contains(first);

			updateMeal(lunch, 0, "LUNCH", at("12:40")).andExpect(status().isOk());

			assertThat(pairOf(lunch)).map(pair -> pair.get("after_glucose_id")).contains(second);
		}
	}

	@Nested
	@DisplayName("혈당 응답의 pairedMealId")
	class PairedMealId {

		@Test
		@DisplayName("식전 값으로만 쓰이는 혈당은 pairedMealId가 없다")
		void beforeOnly() throws Exception {
			meal("LUNCH", at("12:00"));

			createGlucose(110, at("11:50"), "BEFORE_MEAL").andExpect(status().isCreated())
				.andExpect(jsonPath("$.pairedMealId").value(nullValue()));
		}

		@Test
		@DisplayName("혈당이 두 식사의 식후 값이면 가장 늦게 먹은 식사(간식)")
		void latestMeal() throws Exception {
			meal("LUNCH", at("12:00"));
			long snack = meal("SNACK", at("12:40"));

			createGlucose(170, at("14:10"), "OTHER").andExpect(status().isCreated())
				.andExpect(jsonPath("$.pairedMealId").value(snack));
		}

		@Test
		@DisplayName("목록 응답에도 지금 짝을 담는다")
		void inList() throws Exception {
			long lunch = meal("LUNCH", at("12:00"));
			glucose(160, at("14:00"), "OTHER");

			mockMvc
				.perform(get("/glucose-records").param("from", "2026-12-16T00:00:00+09:00")
					.param("to", "2026-12-17T00:00:00+09:00")
					.header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items[0].pairedMealId").value(lunch));
		}

		@Test
		@DisplayName("수정 응답에도 담는다: 식후 60분 측정을 120분으로 고치면 pairedMealId가 생긴다")
		void inUpdate() throws Exception {
			long lunch = meal("LUNCH", at("12:00"));
			long glucose = glucose(160, at("13:00"), "OTHER");

			updateGlucose(glucose, 0, 160, at("14:00"), "OTHER").andExpect(status().isOk())
				.andExpect(jsonPath("$.pairedMealId").value(lunch));
		}

		// 결정: 다시 보낸 요청에는 처음 응답이 아니라 지금 짝을 담는다
		@Test
		@DisplayName("같은 clientRequestId로 다시 보내면 지금 짝 기준: 그사이 식사를 지웠으면 없다")
		void replayShowsCurrent() throws Exception {
			long lunch = meal("LUNCH", at("12:00"));
			var key = UUID.randomUUID();
			createGlucose(key, 160, at("14:00"), "OTHER").andExpect(jsonPath("$.pairedMealId").value(lunch));
			deleteRecord("meal-records", lunch);

			createGlucose(key, 160, at("14:00"), "OTHER").andExpect(status().isOk())
				.andExpect(jsonPath("$.pairedMealId").value(nullValue()));
		}
	}

	@Nested
	@DisplayName("다시 계산")
	class Recalculation {

		@Test
		@DisplayName("식전 · 식후 값이 모두 있으면 상승폭 = 식후 - 식전")
		void rise() throws Exception {
			long before = glucose(110, at("11:45"), "BEFORE_MEAL");
			long lunch = meal("LUNCH", at("12:00"));
			glucose(170, at("14:00"), "AFTER_MEAL");

			var pair = pairOf(lunch).orElseThrow();
			assertThat(pair.get("before_glucose_id")).isEqualTo(before);
			assertThat(((Number) pair.get("rise_mg_dl")).intValue()).isEqualTo(60);
		}

		@Test
		@DisplayName("식전 값을 나중에 기록해도 짝에 반영된다")
		void beforeRecordedLater() throws Exception {
			long lunch = meal("LUNCH", at("12:00"));
			glucose(170, at("14:00"), "AFTER_MEAL");

			long before = glucose(110, at("11:50"), "BEFORE_MEAL");

			assertThat(pairOf(lunch)).map(pair -> pair.get("before_glucose_id")).contains(before);
		}

		@Test
		@DisplayName("식후 혈당을 지우면 짝이 풀린다")
		void glucoseDeleted() throws Exception {
			long lunch = meal("LUNCH", at("12:00"));
			long glucose = glucose(160, at("14:00"), "OTHER");

			deleteRecord("glucose-records", glucose);

			assertThat(pairOf(lunch)).isEmpty();
		}

		@Test
		@DisplayName("식후 혈당의 측정 시각을 식후 창 밖(151분)으로 고치면 짝이 풀린다")
		void glucoseMovedOut() throws Exception {
			long lunch = meal("LUNCH", at("12:00"));
			long glucose = glucose(160, at("14:00"), "OTHER");

			updateGlucose(glucose, 0, 160, at("14:31"), "OTHER").andExpect(status().isOk());

			assertThat(pairOf(lunch)).isEmpty();
		}

		@Test
		@DisplayName("식사를 지우면 짝도 지운다")
		void mealDeleted() throws Exception {
			long lunch = meal("LUNCH", at("12:00"));
			glucose(160, at("14:00"), "OTHER");

			deleteRecord("meal-records", lunch);

			assertThat(pairOf(lunch)).isEmpty();
		}

		@Test
		@DisplayName("다른 사용자의 혈당과는 짝이 되지 않는다")
		void otherUser() throws Exception {
			long lunch = meal("LUNCH", at("12:00"));
			var other = new TestUsers(mockMvc).consented();

			post("/glucose-records", other, glucoseJson(UUID.randomUUID(), 160, at("14:00"), "OTHER"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.pairedMealId").value(nullValue()));

			assertThat(pairOf(lunch)).isEmpty();
		}
	}

	@Nested
	@DisplayName("아침 식사의 공복 값")
	class BreakfastFasting {

		@Test
		@DisplayName("아침 30분 전 안에 식전 값이 없으면 그날 공복 값을 식전 값으로 쓴다")
		void usesFasting() throws Exception {
			long fasting = glucose(100, at("06:30"), "FASTING");
			long breakfast = meal("BREAKFAST", at("08:00"));
			glucose(150, at("10:00"), "AFTER_MEAL");

			var pair = pairOf(breakfast).orElseThrow();
			assertThat(pair.get("before_glucose_id")).isEqualTo(fasting);
			assertThat(((Number) pair.get("rise_mg_dl")).intValue()).isEqualTo(50);
		}

		@Test
		@DisplayName("공복 값을 나중에 기록해도 아침 짝에 반영된다 (아침 90분 전 측정)")
		void fastingRecordedLater() throws Exception {
			long breakfast = meal("BREAKFAST", at("08:00"));
			glucose(150, at("10:00"), "AFTER_MEAL");

			long fasting = glucose(100, at("06:30"), "FASTING");

			assertThat(pairOf(breakfast)).map(pair -> pair.get("before_glucose_id")).contains(fasting);
		}

		@Test
		@DisplayName("공복 측정과 아침 사이에 간식을 나중에 기록하면 공복 값을 쓰지 않게 다시 계산한다")
		void snackBetweenRecordedLater() throws Exception {
			glucose(100, at("06:30"), "FASTING");
			long breakfast = meal("BREAKFAST", at("08:00"));
			glucose(150, at("10:00"), "AFTER_MEAL");

			meal("SNACK", at("07:00"));

			var pair = pairOf(breakfast).orElseThrow();
			assertThat(pair.get("before_glucose_id")).isNull();
			assertThat(pair.get("rise_mg_dl")).isNull();
		}

		@Test
		@DisplayName("공복 기록의 측정 구분을 공복이 아닌 것으로 고치면 아침 짝에서 빠진다")
		void fastingContextChanged() throws Exception {
			long fasting = glucose(100, at("06:30"), "FASTING");
			long breakfast = meal("BREAKFAST", at("08:00"));
			glucose(150, at("10:00"), "AFTER_MEAL");

			updateGlucose(fasting, 0, 100, at("06:30"), "OTHER").andExpect(status().isOk());

			assertThat(pairOf(breakfast).orElseThrow().get("before_glucose_id")).isNull();
		}
	}

	@Nested
	@DisplayName("식후 운동 여부")
	class ExerciseAfterMeal {

		@Test
		@DisplayName("점심 60분 뒤 시작한 운동이 있으면 식후 운동")
		void exercised() throws Exception {
			long lunch = meal("LUNCH", at("12:00"));
			exercise(at("13:00"));
			glucose(140, at("14:00"), "OTHER");

			assertThat(pairOf(lunch).orElseThrow().get("exercise_after_meal")).isEqualTo(true);
		}

		@Test
		@DisplayName("점심 121분 뒤 시작한 운동은 식후 운동이 아니다")
		void tooLate() throws Exception {
			long lunch = meal("LUNCH", at("12:00"));
			glucose(140, at("14:00"), "OTHER");
			exercise(at("14:01"));

			assertThat(pairOf(lunch).orElseThrow().get("exercise_after_meal")).isEqualTo(false);
		}

		@Test
		@DisplayName("운동을 나중에 기록하면 식후 운동이 되고, 지우면 다시 아니게 된다")
		void recordedThenDeleted() throws Exception {
			long lunch = meal("LUNCH", at("12:00"));
			glucose(140, at("14:00"), "OTHER");

			long exercise = exercise(at("12:30"));
			assertThat(pairOf(lunch).orElseThrow().get("exercise_after_meal")).isEqualTo(true);

			deleteRecord("exercise-records", exercise);
			assertThat(pairOf(lunch).orElseThrow().get("exercise_after_meal")).isEqualTo(false);
		}
	}

	@Nested
	@DisplayName("사이에 다른 식사 있음")
	class OtherMealBetween {

		@Test
		@DisplayName("점심 40분 뒤 간식이 있으면 점심 짝에는 표시하고, 간식 짝에는 표시하지 않는다")
		void snackBetween() throws Exception {
			long lunch = meal("LUNCH", at("12:00"));
			long snack = meal("SNACK", at("12:40"));
			glucose(170, at("14:10"), "OTHER");

			assertThat(pairOf(lunch).orElseThrow().get("other_meal_between")).isEqualTo(true);
			assertThat(pairOf(snack).orElseThrow().get("other_meal_between")).isEqualTo(false);
		}

		@Test
		@DisplayName("간식을 나중에 기록하면 점심 짝에 표시되고, 지우면 표시가 없어진다")
		void snackRecordedThenDeleted() throws Exception {
			long lunch = meal("LUNCH", at("12:00"));
			glucose(170, at("14:10"), "OTHER");
			assertThat(pairOf(lunch).orElseThrow().get("other_meal_between")).isEqualTo(false);

			long snack = meal("SNACK", at("12:40"));
			assertThat(pairOf(lunch).orElseThrow().get("other_meal_between")).isEqualTo(true);

			deleteRecord("meal-records", snack);
			assertThat(pairOf(lunch).orElseThrow().get("other_meal_between")).isEqualTo(false);
		}
	}

	@Nested
	@DisplayName("MealPaired 이벤트")
	class MealPairedEvent {

		@Test
		@DisplayName("짝이 생기면 식사 ID · 사용자 ID · 끼니 · 식사 시각을 담아 한 번 발행한다")
		void publishedOnce() throws Exception {
			long lunch = meal("LUNCH", at("12:00"));
			events.clear();

			glucose(160, at("14:00"), "OTHER");

			assertThat(events.stream(MealPaired.class)).singleElement().satisfies(event -> {
				assertThat(event.mealRecordId()).isEqualTo(lunch);
				assertThat(event.userId()).isEqualTo(userIdOf(lunch));
				assertThat(event.mealType()).isEqualTo("LUNCH");
				assertThat(event.eatenAt()).isEqualTo(at("12:00").toInstant());
			});
		}

		@Test
		@DisplayName("혈당 수치 · 상승폭은 담지 않는다 (보상이 수치에 따라 달라지지 않게)")
		void noValues() {
			assertThat(Arrays.stream(MealPaired.class.getRecordComponents()).map(component -> component.getName()))
				.containsExactly("mealRecordId", "userId", "mealType", "eatenAt", "completedAt", "recordedAt", "receivedAt");
		}

		@Test
		@DisplayName("이미 짝이 있는 식사의 식후 값만 바뀌면 발행하지 않는다")
		void afterChangedOnly() throws Exception {
			meal("LUNCH", at("12:00"));
			glucose(160, at("13:40"), "OTHER");
			events.clear();

			glucose(150, at("14:00"), "OTHER");

			assertThat(events.stream(MealPaired.class)).isEmpty();
		}

		@Test
		@DisplayName("짝이 풀렸다가 다시 생기면 다시 발행한다 (보상은 PAIR:식사ID로 한 번만 지급)")
		void republishedAfterUnpair() throws Exception {
			meal("LUNCH", at("12:00"));
			long first = glucose(160, at("14:00"), "OTHER");
			deleteRecord("glucose-records", first);
			events.clear();

			glucose(150, at("14:00"), "OTHER");

			assertThat(events.stream(MealPaired.class)).hasSize(1);
		}
	}

	/**
	 * 식후 알림 시간을 150분으로 바꿔 짝(90분~)이 생겨도 알림 시각이 아직 남은 상황을 만든다. 점심 13:00 → 알림 15:30.
	 */
	@Nested
	@DisplayName("식후 알림")
	class Alarm {

		@BeforeEach
		void alarm150() throws Exception {
			patch("/users/me/profile", "{\"postMealAlarmMinutes\": 150}").andExpect(status().isOk());
		}

		@Test
		@DisplayName("식후 혈당으로 짝이 생기면 알림을 없애고 PostMealAlarmChanged(없음, 순번 2)를 한 번 발행한다")
		void pairedCancels() throws Exception {
			long lunch = meal("LUNCH", at("13:00"));
			events.clear();

			glucose(160, at("14:30"), "OTHER");

			assertThat(events.stream(PostMealAlarmChanged.class)).singleElement().satisfies(event -> {
				assertThat(event.mealRecordId()).isEqualTo(lunch);
				assertThat(event.alarmAt()).isNull();
				assertThat(event.sequence()).isEqualTo(2);
			});
			assertThat(alarmOf(lunch)).containsEntry("post_meal_alarm_at", null).containsEntry("post_meal_alarm_seq", 2L);
		}

		@Test
		@DisplayName("식후 혈당을 지워 짝이 풀리면 다시 예약하고 PostMealAlarmChanged(15:30, 순번 3)를 발행한다")
		void unpairedReschedules() throws Exception {
			long lunch = meal("LUNCH", at("13:00"));
			long glucose = glucose(160, at("14:30"), "OTHER");
			events.clear();

			deleteRecord("glucose-records", glucose);

			assertThat(events.stream(PostMealAlarmChanged.class)).singleElement().satisfies(event -> {
				assertThat(event.mealRecordId()).isEqualTo(lunch);
				assertThat(event.alarmAt()).isEqualTo(at("15:30").toInstant());
				assertThat(event.sequence()).isEqualTo(3);
			});
		}

		@Test
		@DisplayName("식후 혈당을 창 밖으로 고쳐 짝이 풀려도 다시 예약한다")
		void movedOutReschedules() throws Exception {
			long lunch = meal("LUNCH", at("13:00"));
			long glucose = glucose(160, at("14:30"), "OTHER");
			events.clear();

			updateGlucose(glucose, 0, 160, at("14:29"), "OTHER").andExpect(status().isOk());

			assertThat(events.stream(PostMealAlarmChanged.class)).singleElement()
				.satisfies(event -> assertThat(event.alarmAt()).isEqualTo(at("15:30").toInstant()));
		}

		@Test
		@DisplayName("식사 시각을 고쳐 짝이 생기면 알림 없음으로 한 번만 발행한다 (재예약 이벤트를 따로 내지 않는다)")
		void eatenAtFixedPairs() throws Exception {
			long lunch = meal("LUNCH", at("13:20"));
			glucose(160, at("14:30"), "OTHER");
			events.clear();

			updateMeal(lunch, 0, "LUNCH", at("13:00")).andExpect(status().isOk())
				.andExpect(jsonPath("$.postMealAlarmAt").value(nullValue()));

			assertThat(events.stream(PostMealAlarmChanged.class)).singleElement().satisfies(event -> {
				assertThat(event.alarmAt()).isNull();
				assertThat(event.sequence()).isEqualTo(2);
			});
		}

		@Test
		@DisplayName("식사 시각을 고쳐 짝이 풀리면 새 식사 시각 기준으로 예약한다")
		void eatenAtFixedUnpairs() throws Exception {
			long lunch = meal("LUNCH", at("13:00"));
			glucose(160, at("14:30"), "OTHER");
			events.clear();

			updateMeal(lunch, 0, "LUNCH", at("13:10")).andExpect(status().isOk())
				.andExpect(jsonPath("$.postMealAlarmAt").value("2026-12-16T06:40:00Z"));

			assertThat(events.stream(PostMealAlarmChanged.class)).singleElement().satisfies(event -> {
				assertThat(event.alarmAt()).isEqualTo(at("15:40").toInstant());
				assertThat(event.sequence()).isEqualTo(3);
			});
		}

		@Test
		@DisplayName("혈당 하나로 두 식사의 짝이 생기면 식사마다 한 번씩 발행한다")
		void oncePerMeal() throws Exception {
			long lunch = meal("LUNCH", at("13:00"));
			long snack = meal("SNACK", at("13:05"));
			events.clear();

			glucose(160, at("14:35"), "OTHER");

			assertThat(events.stream(PostMealAlarmChanged.class)).extracting(PostMealAlarmChanged::mealRecordId)
				.containsExactlyInAnyOrder(lunch, snack);
		}

		// 결정: 식후 알림 칸은 식사 version 비교에서 뺀다
		@Test
		@DisplayName("혈당 기록으로 알림이 바뀌어도 식사 version은 그대로라 미리 읽은 version으로 수정할 수 있다")
		void versionUnchanged() throws Exception {
			long lunch = meal("LUNCH", at("13:00"));
			glucose(160, at("14:30"), "OTHER");

			updateMeal(lunch, 0, "LUNCH", at("13:00"), "비빔밥").andExpect(status().isOk())
				.andExpect(jsonPath("$.version").value(1));
		}
	}

	// ---- 도우미 ----

	static OffsetDateTime at(String seoulTime) {
		return OffsetDateTime.parse("2026-12-16T" + seoulTime + ":00+09:00");
	}

	long meal(String mealType, OffsetDateTime eatenAt) throws Exception {
		var json = "{\"clientRequestId\": \"" + UUID.randomUUID() + "\", \"mealType\": \"" + mealType
				+ "\", \"eatenAt\": \"" + eatenAt + "\"}";
		return idOf(post("/meal-records", access, json).andExpect(status().isCreated()));
	}

	long glucose(int value, OffsetDateTime measuredAt, String context) throws Exception {
		return idOf(createGlucose(value, measuredAt, context).andExpect(status().isCreated()));
	}

	ResultActions createGlucose(int value, OffsetDateTime measuredAt, String context) throws Exception {
		return createGlucose(UUID.randomUUID(), value, measuredAt, context);
	}

	ResultActions createGlucose(UUID key, int value, OffsetDateTime measuredAt, String context) throws Exception {
		return post("/glucose-records", access, glucoseJson(key, value, measuredAt, context));
	}

	static String glucoseJson(UUID key, int value, OffsetDateTime measuredAt, String context) {
		return "{\"clientRequestId\": \"" + key + "\", \"valueMgDl\": " + value + ", \"measuredAt\": \"" + measuredAt
				+ "\", \"context\": \"" + context + "\"}";
	}

	long exercise(OffsetDateTime startedAt) throws Exception {
		var json = "{\"clientRequestId\": \"" + UUID.randomUUID() + "\", \"kind\": \"WALK\", \"startedAt\": \""
				+ startedAt + "\", \"durationMin\": 30, \"intensity\": \"MODERATE\"}";
		return idOf(post("/exercise-records", access, json).andExpect(status().isCreated()));
	}

	ResultActions updateMeal(long id, long version, String mealType, OffsetDateTime eatenAt) throws Exception {
		return updateMeal(id, version, mealType, eatenAt, null);
	}

	ResultActions updateMeal(long id, long version, String mealType, OffsetDateTime eatenAt, String menu)
			throws Exception {
		var json = "{\"version\": " + version + ", \"mealType\": \"" + mealType + "\", \"eatenAt\": \"" + eatenAt
				+ "\"" + (menu == null ? "" : ", \"menuText\": \"" + menu + "\"") + "}";
		return patch("/meal-records/" + id, json);
	}

	ResultActions updateGlucose(long id, long version, int value, OffsetDateTime measuredAt, String context)
			throws Exception {
		var json = "{\"version\": " + version + ", \"valueMgDl\": " + value + ", \"measuredAt\": \"" + measuredAt
				+ "\", \"context\": \"" + context + "\"}";
		return patch("/glucose-records/" + id, json);
	}

	void deleteRecord(String path, long id) throws Exception {
		mockMvc.perform(delete("/" + path + "/" + id).header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
			.andExpect(status().isNoContent());
	}

	ResultActions post(String path, String token, String json) throws Exception {
		return mockMvc.perform(MockMvcRequestBuilders.post(path)
			.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
			.contentType(MediaType.APPLICATION_JSON)
			.content(json));
	}

	ResultActions patch(String path, String json) throws Exception {
		return mockMvc.perform(MockMvcRequestBuilders.patch(path)
			.header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON)
			.content(json));
	}

	static long idOf(ResultActions result) throws Exception {
		return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	Optional<Map<String, Object>> pairOf(long mealId) {
		return jdbc.queryForList("select * from meal_glucose_pairs where meal_record_id = ?", mealId)
			.stream()
			.findFirst();
	}

	Map<String, Object> alarmOf(long mealId) {
		return jdbc.queryForMap("select post_meal_alarm_at, post_meal_alarm_seq from meal_records where id = ?",
				mealId);
	}

	long userIdOf(long mealId) {
		return jdbc.queryForObject("select user_id from meal_records where id = ?", Long.class, mealId);
	}

}
