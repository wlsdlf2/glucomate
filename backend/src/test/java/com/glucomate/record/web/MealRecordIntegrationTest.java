package com.glucomate.record.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Arrays;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.glucomate.record.MealRecorded;
import com.glucomate.record.PostMealAlarmChanged;
import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
@DisplayName("식사 기록 생성")
class MealRecordIntegrationTest {

	/** TestClock 기본 시각(2026-12-16T00:00Z = 서울 09:00)보다 30분 전 */
	static final String EATEN_AT = "2026-12-16T08:30:00+09:00";

	/** 식사 시각 + 기본 식후 알림 120분 */
	static final String ALARM_AT = "2026-12-16T01:30:00Z";

	/** 식후 알림 시각(08:00)이 이미 지난 식사 */
	static final String LATE_EATEN_AT = "2026-12-16T06:00:00+09:00";

	/** 로그 · 응답에 남으면 안 되는 값. 우연히 겹치지 않을 만큼 드문 값으로 */
	static final String SECRET_MENU = "비밀메뉴-M4Z";

	@Autowired
	MockMvc mockMvc;

	TestUsers users;

	@Autowired
	JwtDecoder jwtDecoder;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	ApplicationEvents events;

	@BeforeEach
	void setUpUsers() {
		users = new TestUsers(mockMvc);
	}

	@Test
	@DisplayName("앱에서 저장하면 201이고 저장한 값과 postMealAlarmAt(식사 시각 + 120분)을 돌려준다")
	void created() throws Exception {
		postMeal(users.consented(), "{\"clientRequestId\": \"" + UUID.randomUUID()
				+ "\", \"mealType\": \"DINNER\", \"eatenAt\": \"" + EATEN_AT
				+ "\", \"menuText\": \"김치찌개, 흰밥\", \"carbsLevel\": \"HIGH\", \"source\": \"APP\"}")
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.id").isNumber())
			.andExpect(jsonPath("$.mealType").value("DINNER"))
			.andExpect(jsonPath("$.eatenAt").value("2026-12-15T23:30:00Z"))
			.andExpect(jsonPath("$.menuText").value("김치찌개, 흰밥"))
			.andExpect(jsonPath("$.carbsG").value(nullValue()))
			.andExpect(jsonPath("$.carbsLevel").value("HIGH"))
			.andExpect(jsonPath("$.source").value("APP"))
			.andExpect(jsonPath("$.postMealAlarmAt").value(ALARM_AT));
	}

	@Test
	@DisplayName("알림 버튼 형식(메뉴 없음 · source NOTIFICATION)도 저장한다. missionId · notificationId는 무시한다")
	void fromNotification() throws Exception {
		postMeal(users.consented(), "{\"clientRequestId\": \"" + UUID.randomUUID()
				+ "\", \"mealType\": \"LUNCH\", \"eatenAt\": \"" + EATEN_AT
				+ "\", \"carbsLevel\": \"MEDIUM\", \"source\": \"NOTIFICATION\", \"notificationId\": 9031, \"missionId\": 77}")
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.menuText").value(nullValue()))
			.andExpect(jsonPath("$.carbsLevel").value("MEDIUM"))
			.andExpect(jsonPath("$.source").value("NOTIFICATION"))
			.andExpect(jsonPath("$.postMealAlarmAt").value(ALARM_AT));
	}

	@Test
	@DisplayName("source를 보내지 않으면 APP으로 저장한다")
	void defaultSource() throws Exception {
		postMeal(users.consented(), body(UUID.randomUUID(), EATEN_AT, "김밥", null, null))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.source").value("APP"));
	}

	@Test
	@DisplayName("탄수화물을 g로 보내면 carbsG에 담고 carbsLevel은 null")
	void carbsGrams() throws Exception {
		postMeal(users.consented(), body(UUID.randomUUID(), EATEN_AT, null, 65, null))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.carbsG").value(65))
			.andExpect(jsonPath("$.carbsLevel").value(nullValue()));
	}

	@Test
	@DisplayName("식후 알림 시간을 90분으로 바꾼 사용자는 postMealAlarmAt이 식사 시각 + 90분")
	void profileAlarmMinutes() throws Exception {
		var access = users.consented();
		mockMvc.perform(patch("/users/me/profile").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"postMealAlarmMinutes\": 90}")).andExpect(status().isOk());

		postMeal(access, body(UUID.randomUUID(), EATEN_AT, null, null, "LOW")).andExpect(status().isCreated())
			.andExpect(jsonPath("$.postMealAlarmAt").value("2026-12-16T01:00:00Z"));
	}

	@Test
	@DisplayName("식후 알림 시각이 이미 지난 식사는 postMealAlarmAt이 null")
	void alarmAlreadyPassed() throws Exception {
		postMeal(users.consented(), body(UUID.randomUUID(), LATE_EATEN_AT, null, null, "LOW"))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.postMealAlarmAt").value(nullValue()));
	}

	@Nested
	@DisplayName("입력 검증")
	@ExtendWith(OutputCaptureExtension.class)
	class Validation {

		@Test
		@DisplayName("메뉴 · 탄수화물 g가 범위 밖이면 400 VALIDATION_FAILED이고 errors에 항목을 담는다")
		void fieldCodes() throws Exception {
			postMeal(users.consented(), body(UUID.randomUUID(), EATEN_AT, "가".repeat(101), 501, null))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("menuText", "carbsG")))
				.andExpect(jsonPath("$.errors[*].code").value(everyItem(is("VALIDATION_FAILED"))));
		}

		@Test
		@DisplayName("탄수화물 g와 레벨을 함께 보내면 400이고 errors의 항목은 carbsG")
		void carbsBoth() throws Exception {
			postMeal(users.consented(), body(UUID.randomUUID(), EATEN_AT, null, 60, "HIGH"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("carbsG"));
		}

		@Test
		@DisplayName("식사 시각이 서버 시각 + 5분을 넘으면 errors에 RECORDED_AT_IN_FUTURE")
		void future() throws Exception {
			postMeal(users.consented(), body(UUID.randomUUID(), "2026-12-16T09:05:01+09:00", null, null, null))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("eatenAt"))
				.andExpect(jsonPath("$.errors[0].code").value("RECORDED_AT_IN_FUTURE"));
		}

		@Test
		@DisplayName("필수 항목(clientRequestId · mealType · eatenAt)이 없으면 400 VALIDATION_FAILED")
		void requiredFields() throws Exception {
			postMeal(users.consented(), "{}").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[*].field")
					.value(containsInAnyOrder("clientRequestId", "mealType", "eatenAt")));
		}

		@Test
		@DisplayName("없는 끼니면 400 VALIDATION_FAILED")
		void unknownMealType() throws Exception {
			postMeal(users.consented(), "{\"clientRequestId\": \"" + UUID.randomUUID()
					+ "\", \"mealType\": \"BRUNCH\", \"eatenAt\": \"" + EATEN_AT + "\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
		}

		@Test
		@DisplayName("거부한 요청의 응답과 로그에 메뉴가 남지 않는다")
		void noMenuInResponseOrLog(CapturedOutput output) throws Exception {
			var response = postMeal(users.consented(),
					body(UUID.randomUUID(), EATEN_AT, SECRET_MENU + "가".repeat(100), null, null))
				.andExpect(status().isBadRequest())
				.andReturn()
				.getResponse()
				.getContentAsString();

			assertThat(response).doesNotContain(SECRET_MENU);
			assertThat(output.getAll()).doesNotContain(SECRET_MENU);
		}

	}

	@Nested
	@DisplayName("동의")
	class Consent {

		@Test
		@DisplayName("민감정보 동의를 철회하면 403 HEALTH_CONSENT_REVOKED이고 저장되지 않는다")
		void revoked() throws Exception {
			var access = users.consented();
			mockMvc.perform(post("/users/me/consents").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content(
						"{\"consents\": [{\"type\": \"SENSITIVE_HEALTH\", \"version\": \"2026-12-01\", \"agreed\": false}]}"))
				.andExpect(status().isOk());
			var key = UUID.randomUUID();

			postMeal(access, body(key, EATEN_AT, null, null, null)).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("HEALTH_CONSENT_REVOKED"));

			assertThat(countByKey(key)).isZero();
		}

		@Test
		@DisplayName("필수 동의 전이면 403 CONSENT_REQUIRED")
		void requiredConsent() throws Exception {
			postMeal(users.loggedIn(), body(UUID.randomUUID(), EATEN_AT, null, null, null))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("CONSENT_REQUIRED"));
		}

	}

	@Nested
	@DisplayName("이벤트")
	class Event {

		@Test
		@DisplayName("저장하면 MealRecorded와 PostMealAlarmChanged(알림 시각, 순번 1)를 발행한다")
		void published() throws Exception {
			var access = users.consented();
			long recordId = createdId(postMeal(access, body(UUID.randomUUID(), EATEN_AT, "김밥", null, "MEDIUM")));
			long userId = userIdOf(access);

			assertThat(events.stream(MealRecorded.class)).singleElement().satisfies(event -> {
				assertThat(event.recordId()).isEqualTo(recordId);
				assertThat(event.userId()).isEqualTo(userId);
				assertThat(event.mealType()).isEqualTo("DINNER");
				assertThat(event.eatenAt()).hasToString("2026-12-15T23:30:00Z");
				assertThat(event.source()).isEqualTo("APP");
			});
			assertThat(events.stream(PostMealAlarmChanged.class)).singleElement().satisfies(event -> {
				assertThat(event.mealRecordId()).isEqualTo(recordId);
				assertThat(event.userId()).isEqualTo(userId);
				assertThat(event.alarmAt()).hasToString(ALARM_AT);
				assertThat(event.sequence()).isEqualTo(1);
			});
			assertThat(alarmSequenceOf(recordId)).isEqualTo(1);
		}

		@Test
		@DisplayName("알림 시각이 이미 지났으면 PostMealAlarmChanged를 발행하지 않고 순번은 0")
		void noAlarmEventWhenPassed() throws Exception {
			long recordId = createdId(
					postMeal(users.consented(), body(UUID.randomUUID(), LATE_EATEN_AT, null, null, "LOW")));

			assertThat(events.stream(MealRecorded.class)).hasSize(1);
			assertThat(events.stream(PostMealAlarmChanged.class)).isEmpty();
			assertThat(alarmSequenceOf(recordId)).isZero();
		}

		@Test
		@DisplayName("저장에 실패하면 아무 이벤트도 발행하지 않는다")
		void notPublishedOnFailure() throws Exception {
			postMeal(users.consented(), body(UUID.randomUUID(), EATEN_AT, null, 501, null))
				.andExpect(status().isBadRequest());

			assertThat(events.stream(MealRecorded.class)).isEmpty();
			assertThat(events.stream(PostMealAlarmChanged.class)).isEmpty();
		}

		@Test
		@DisplayName("MealRecorded에는 메뉴 · 탄수화물이 없다 (받는 쪽이 먹은 것에 따라 보상을 바꿀 수 없게)")
		void noMenuOrCarbs() {
			var fields = Arrays.stream(MealRecorded.class.getRecordComponents()).map(c -> c.getName()).toList();

			assertThat(fields).containsExactlyInAnyOrder("recordId", "userId", "mealType", "eatenAt", "source", "recordedAt",
					"receivedAt");
		}

	}

	static String body(UUID key, String eatenAt, String menu, Integer carbsG, String carbsLevel) {
		return "{\"clientRequestId\": \"" + key + "\", \"mealType\": \"DINNER\", \"eatenAt\": \"" + eatenAt + "\""
				+ (menu == null ? "" : ", \"menuText\": \"" + menu + "\"")
				+ (carbsG == null ? "" : ", \"carbsG\": " + carbsG)
				+ (carbsLevel == null ? "" : ", \"carbsLevel\": \"" + carbsLevel + "\"") + "}";
	}

	ResultActions postMeal(String access, String json) throws Exception {
		return mockMvc.perform(post("/meal-records").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON)
			.content(json));
	}

	static long createdId(ResultActions result) throws Exception {
		var response = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(response, "$.id")).longValue();
	}

	int countByKey(UUID key) {
		return jdbc.queryForObject("select count(*) from meal_records where client_request_id = ?", Integer.class,
				key);
	}

	long alarmSequenceOf(long recordId) {
		return jdbc.queryForObject("select post_meal_alarm_seq from meal_records where id = ?", Long.class, recordId);
	}

	long userIdOf(String access) {
		return Long.parseLong(jwtDecoder.decode(access).getSubject());
	}

}
