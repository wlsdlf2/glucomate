package com.glucomate.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.glucomate.notification.application.AlarmService;
import com.glucomate.notification.push.FakePushSender;
import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestClock;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

@IntegrationTest
@AutoConfigureMockMvc
class AlarmIntegrationTest {

	/** 서울 2026-12-16(수) 07:00 */
	static final Instant MORNING = Instant.parse("2026-12-15T22:00:00Z");

	static final LocalDate TODAY = LocalDate.of(2026, 12, 16);

	@Autowired
	MockMvc mockMvc;

	@Autowired
	TestClock clock;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	AlarmService alarms;

	@Autowired
	FakePushSender pushes;

	String access;

	String socialToken;

	String device;

	long userId;

	@BeforeEach
	void setUp() throws Exception {
		clock.setInstant(MORNING);
		socialToken = "fake-" + UUID.randomUUID();
		access = new TestUsers(mockMvc).consented(socialToken);
		userId = userIdOf(access);
		device = "tok-" + UUID.randomUUID();
		perform(post("/device-tokens", "{\"platform\":\"ANDROID\",\"token\":\"" + device + "\"}"))
			.andExpect(status().isNoContent());
	}

	/** 서울 시각 hh:mm로 시계를 옮기고 그 시각의 알림을 돌린다 */
	void runAt(String seoulTime) throws Exception {
		runAt(TODAY, seoulTime);
	}

	void runAt(java.time.LocalDate date, String seoulTime) throws Exception {
		var instant = date.atTime(java.time.LocalTime.parse(seoulTime)).atZone(java.time.ZoneId.of("Asia/Seoul"))
			.toInstant();
		clock.setInstant(instant);
		access = new TestUsers(mockMvc).loggedIn(socialToken);
		alarms.runFor(userId, instant);
	}

	@Nested
	@DisplayName("생활 시간")
	class Routine {

		@Test
		@DisplayName("프로필에서 생활 시간 · 알림 대상 끼니를 바꾸고 볼 수 있다, 기본값은 07:00 · 07:30 · 08:00 · 12:30 · 19:00 · 23:00 · 저녁")
		void routine() throws Exception {
			perform(get("/users/me")).andExpect(jsonPath("$.profile.fastingTime").value("07:30:00"))
				.andExpect(jsonPath("$.profile.alarmMeals[0]").value("DINNER"))
				.andExpect(jsonPath("$.profile.measureFrequency").value("DAILY_1_2"));

			perform(patch("/users/me/profile",
					"{\"dinnerTime\":\"18:30\",\"alarmMeals\":[\"LUNCH\",\"DINNER\"],\"measureFrequency\":\"DAILY_3_PLUS\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.profile.dinnerTime").value("18:30:00"))
				.andExpect(jsonPath("$.profile.alarmMeals.length()").value(2))
				.andExpect(jsonPath("$.profile.measureFrequency").value("DAILY_3_PLUS"));
		}

		@Test
		@DisplayName("알림 대상 끼니에 빈 값이 있으면 400 (500 아님)")
		void nullMeal() throws Exception {
			perform(patch("/users/me/profile", "{\"alarmMeals\":[\"DINNER\", null]}")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("alarmMeals"));
		}

		@Test
		@DisplayName("알림 대상 끼니 · 측정 빈도가 틀리면 400이고 아무것도 바꾸지 않는다")
		void invalid() throws Exception {
			perform(patch("/users/me/profile", "{\"dinnerTime\":\"18:30\",\"alarmMeals\":[\"SNACK\"]}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("alarmMeals"));
			perform(patch("/users/me/profile", "{\"measureFrequency\":\"SOMETIMES\"}")).andExpect(status().isBadRequest());

			perform(get("/users/me")).andExpect(jsonPath("$.profile.dinnerTime").value("19:00:00"));
		}

	}

	@Nested
	@DisplayName("발송")
	class Sending {

		@Test
		@DisplayName("건강정보 동의를 철회했으면 기록 알림을 보내지 않는다")
		void healthRevoked() throws Exception {
			perform(post("/users/me/consents",
					"{\"consents\":[{\"type\":\"SENSITIVE_HEALTH\",\"version\":\"2026-12-01\",\"agreed\":false}]}"))
				.andExpect(status().isOk());

			runAt("07:30");

			assertThat(pushes.sentTo(device)).isEmpty();
		}

		@Test
		@DisplayName("공복 측정 시각에 공복 알림을 한 번만 보낸다 (문구에 수치 없음)")
		void fasting() throws Exception {
			runAt("07:30");
			runAt("07:40");

			assertThat(pushes.sentTo(device)).singleElement().satisfies(m -> {
				assertThat(m.get("type")).isEqualTo("FASTING");
				assertThat(m.title() + m.body()).doesNotContainPattern("\\d");
			});
			assertThat(jdbc.queryForObject("select count(*) from notification_logs where user_id = ? and type = 'FASTING'",
					Integer.class, userId))
				.isEqualTo(1);
		}

		@Test
		@DisplayName("오늘 공복을 적었으면 공복 알림이 없다")
		void fastingRecorded() throws Exception {
			runAt("07:10");
			perform(post("/glucose-records", """
					{"clientRequestId": "%s", "valueMgDl": 110, "measuredAt": "2026-12-15T22:10:00Z", "context": "FASTING"}"""
				.formatted(UUID.randomUUID()))).andExpect(status().isCreated());

			runAt("07:30");

			assertThat(pushes.sentTo(device)).isEmpty();
		}

		@Test
		@DisplayName("끈 유형은 보내지 않는다 (알림 설정)")
		void disabled() throws Exception {
			perform(patch("/notification-settings", "{\"items\":[{\"type\":\"FASTING\",\"enabled\":false}]}"))
				.andExpect(status().isOk());
			perform(get("/notification-settings")).andExpect(status().isOk())
				.andExpect(jsonPath("$.items[?(@.type=='FASTING')].enabled").value(false))
				.andExpect(jsonPath("$.items[?(@.type=='MEAL_CHECK')].enabled").value(true));

			runAt("07:30");

			assertThat(pushes.sentTo(device)).isEmpty();
		}

		@Test
		@DisplayName("켜고 끌 수 없는 유형(인사이트 등)을 바꾸려 하면 400 VALIDATION_FAILED")
		void unknownSettingType() throws Exception {
			perform(patch("/notification-settings", "{\"items\":[{\"type\":\"INSIGHT\",\"enabled\":false}]}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
		}

		@Test
		@DisplayName("저녁 시각 + 60분까지 저녁 기록이 없으면 끼니 확인 (끼니 이름은 넣고 수치는 없음)")
		void mealCheck() throws Exception {
			runAt("20:00");

			assertThat(pushes.sentTo(device)).anySatisfy(m -> {
				assertThat(m.get("type")).isEqualTo("MEAL_CHECK");
				assertThat(m.get("mealType")).isEqualTo("DINNER");
				assertThat(m.title()).contains("저녁");
				// 알림 버튼으로 기록할 식사 시각 = 평소 저녁 시각
				assertThat(java.time.Instant.parse(m.get("eatenAt")).atZone(java.time.ZoneId.of("Asia/Seoul"))
					.toLocalTime()).isEqualTo(java.time.LocalTime.of(19, 0));
			});
		}

		@Test
		@DisplayName("취침 전 복약 시점에 알림, 문구에 약 이름이 없다")
		void medication() throws Exception {
			perform(post("/medication-schedules",
					"{\"slot\":\"BEDTIME\",\"labels\":[\"혈압약\"],\"repeat\":\"DAILY\",\"daysOfWeek\":[]}"))
				.andExpect(status().isCreated());

			runAt("23:00");

			assertThat(pushes.sentTo(device)).anySatisfy(m -> {
				assertThat(m.get("type")).isEqualTo("MEDICATION");
				assertThat(m.title()).isEqualTo("등록한 취침 전 복약 시간이에요");
				assertThat(m.title() + m.body()).doesNotContain("혈압약");
				assertThat(m.get("scheduleId")).isNotNull();
			});
		}

		@Test
		@DisplayName("온보딩에서 약이 없다고 답했어도 나중에 복약 일정을 만들면 알림을 보낸다")
		void medicationAddedLater() throws Exception {
			perform(patch("/users/me/profile", "{\"usesMedication\": false}")).andExpect(status().isOk());
			perform(post("/medication-schedules",
					"{\"slot\":\"BEDTIME\",\"labels\":[],\"repeat\":\"DAILY\",\"daysOfWeek\":[]}"))
				.andExpect(status().isCreated());

			runAt("23:00");

			assertThat(pushes.sentTo(device)).anySatisfy(m -> assertThat(m.get("type")).isEqualTo("MEDICATION"));
		}

		@Test
		@DisplayName("자정 직전에 보낸 취침 전 복약 알림은 자정 뒤 회차에서 다시 보내지 않는다")
		void medicationAcrossMidnight() throws Exception {
			perform(patch("/users/me/profile", "{\"bedTime\": \"23:40\"}")).andExpect(status().isOk());
			perform(post("/medication-schedules",
					"{\"slot\":\"BEDTIME\",\"labels\":[\"혈압약\"],\"repeat\":\"DAILY\",\"daysOfWeek\":[]}"))
				.andExpect(status().isCreated());

			runAt("23:40");
			runAt(TODAY.plusDays(1), "00:00");

			assertThat(pushes.sentTo(device)).filteredOn(m -> "MEDICATION".equals(m.get("type"))).hasSize(1);
			assertThat(jdbc.queryForObject(
					"select count(*) from notification_logs where user_id = ? and type = 'MEDICATION'", Integer.class,
					userId))
				.isEqualTo(1);
		}

		@Test
		@DisplayName("식후 측정 예약 시각에 식후 알림 (대상 식사 id를 함께)")
		void postMeal() throws Exception {
			// 하루 1~2회 측정이면 식후 알림은 고른 끼니 하나만
			perform(patch("/users/me/profile", "{\"alarmMeals\":[\"LUNCH\"]}")).andExpect(status().isOk());
			runAt("12:00");
			var body = perform(post("/meal-records", """
					{"clientRequestId": "%s", "mealType": "LUNCH", "eatenAt": "2026-12-16T03:00:00Z"}"""
				.formatted(UUID.randomUUID()))).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
			long mealId = ((Number) JsonPath.read(body, "$.id")).longValue();
			Awaitility.await().atMost(Duration.ofSeconds(5)).until(() -> jdbc.queryForObject(
					"select count(*) from post_meal_alarm_schedules where meal_record_id = ? and alarm_at is not null",
					Integer.class, mealId) == 1);

			runAt("14:00");

			assertThat(pushes.sentTo(device)).anySatisfy(m -> {
				assertThat(m.get("type")).isEqualTo("POST_MEAL");
				assertThat(m.get("mealRecordId")).isEqualTo(String.valueOf(mealId));
			});
		}

		@Test
		@DisplayName("진행 중 실험의 대상 끼니 30분 전에 실험 알림")
		void mission() throws Exception {
			jdbc.update("""
					insert into user_missions (user_id, template_code, title, reason, target_meal_type, status,
					  target_count, success_count, suggested_on, start_date, starts_at, ends_at, created_at, updated_at)
					values (?, 'M-01', '실험', '이유', 'DINNER', 'IN_PROGRESS', 3, 0, ?, ?, ?, ?, ?, ?)""", userId,
					java.sql.Date.valueOf(TODAY), java.sql.Date.valueOf(TODAY), Timestamp.from(MORNING),
					Timestamp.from(Instant.parse("2026-12-22T15:00:00Z")), Timestamp.from(MORNING),
					Timestamp.from(MORNING));

			runAt("18:30");

			assertThat(pushes.sentTo(device)).anySatisfy(m -> assertThat(m.get("type")).isEqualTo("MISSION"));
		}

	}

	/** 지난 며칠 동안 응답 없이 보낸 알림 */
	void ignoredBefore(String type, int count) {
		for (int d = 1; d <= count; d++) {
			var at = Timestamp.from(MORNING.plusSeconds(1800).minus(Duration.ofDays(d)));
			jdbc.update("""
					insert into notification_logs (user_id, type, dedup_key, status, scheduled_at, sent_at, created_at)
					values (?, ?, ?, 'SENT', ?, ?, ?)""", userId, type, type + ":ignored-" + d, at, at, at);
		}
	}

	@Nested
	@DisplayName("자동 빈도 조절")
	class Frequency {

		@Test
		@DisplayName("같은 알림이 연속 5번 응답이 없으면 절반으로 줄이고, 알림 설정에 보이며, 원래대로 되돌릴 수 있다")
		void reduceAndReset() throws Exception {
			ignoredBefore("FASTING", 5);

			runAt("07:30");

			perform(get("/notification-settings")).andExpect(jsonPath("$.reduced.length()").value(1))
				.andExpect(jsonPath("$.reduced[0].type").value("FASTING"))
				.andExpect(jsonPath("$.reduced[0].level").value("HALF"));
			perform(post("/notification-settings/reset-frequency", "{}")).andExpect(status().isOk())
				.andExpect(jsonPath("$.reduced.length()").value(0));

			// 되돌린 뒤 다음 회차가 옛 무응답을 다시 세어 또 줄이지 않는다
			runAt("07:40");
			perform(get("/notification-settings")).andExpect(jsonPath("$.reduced.length()").value(0));
		}

		@Test
		@DisplayName("방금 보낸 다섯 번째 알림은 아직 무응답으로 세지 않는다")
		void justSent() throws Exception {
			ignoredBefore("FASTING", 4);

			runAt("07:30");
			runAt("07:50");

			perform(get("/notification-settings")).andExpect(jsonPath("$.reduced.length()").value(0));
		}

		@Test
		@DisplayName("알림을 누르지 않았어도 그날 공복을 적었으면 무응답이 아니다")
		void recordedWithoutTap() throws Exception {
			ignoredBefore("FASTING", 5);
			recordFasting("2026-12-14T22:35:00Z");

			runAt("07:30");

			perform(get("/notification-settings")).andExpect(jsonPath("$.reduced.length()").value(0));
		}

		@Test
		@DisplayName("줄어든 뒤 알림을 누르지 않고 기록만 해도 한 단계 복구한다")
		void recordRestores() throws Exception {
			ignoredBefore("FASTING", 5);
			runAt("07:30");
			runAt(TODAY.plusDays(2), "07:30");
			perform(get("/notification-settings")).andExpect(jsonPath("$.reduced.length()").value(1));
			clock.setInstant(Instant.parse("2026-12-17T22:40:00Z"));
			recordFasting("2026-12-17T22:35:00Z");

			runAt(TODAY.plusDays(2), "07:50");

			perform(get("/notification-settings")).andExpect(jsonPath("$.reduced.length()").value(0));
		}

		void recordFasting(String measuredAt) throws Exception {
			perform(post("/glucose-records", """
					{"clientRequestId": "%s", "valueMgDl": 110, "measuredAt": "%s", "context": "FASTING"}"""
				.formatted(UUID.randomUUID(), measuredAt))).andExpect(status().isCreated());
		}

		@Test
		@DisplayName("4번이면 줄이지 않는다")
		void four() throws Exception {
			ignoredBefore("FASTING", 4);

			runAt("07:30");

			perform(get("/notification-settings")).andExpect(jsonPath("$.reduced.length()").value(0));
		}

		@Test
		@DisplayName("줄인 뒤 알림에 응답하면 한 단계 복구한다")
		void answered() throws Exception {
			ignoredBefore("FASTING", 5);
			runAt("07:30");
			var id = pushes.sentTo(device).getLast().get("notificationId");

			perform(post("/notifications/" + id + "/responses", "{\"response\":\"OPENED\"}"))
				.andExpect(status().isNoContent());

			perform(get("/notification-settings")).andExpect(jsonPath("$.reduced.length()").value(0));
			runAt("07:40");
			perform(get("/notification-settings")).andExpect(jsonPath("$.reduced.length()").value(0));
		}

	}

	@Nested
	@DisplayName("기록 공백")
	class Gap {

		@Test
		@DisplayName("마지막 기록(없으면 가입) 후 8일째에는 저녁 시각에 다시 시작 알림 하나 (수치 없음)")
		void weekly() throws Exception {
			jdbc.update("update users set created_at = ? where id = ?", Timestamp.from(MORNING.minus(Duration.ofDays(8))),
					userId);

			runAt("07:30");
			runAt("19:00");

			assertThat(pushes.sentTo(device)).singleElement().satisfies(m -> {
				assertThat(m.get("type")).isEqualTo("REENGAGE");
				assertThat(m.title() + m.body()).doesNotContainPattern("\\d");
			});
		}

		@Test
		@DisplayName("기록이 있으면 마지막 기록 시각부터 센다")
		void recorded() throws Exception {
			jdbc.update("update users set created_at = ? where id = ?", Timestamp.from(MORNING.minus(Duration.ofDays(30))),
					userId);
			perform(post("/glucose-records", """
					{"clientRequestId": "%s", "valueMgDl": 110, "measuredAt": "2026-12-15T21:50:00Z", "context": "FASTING"}"""
				.formatted(UUID.randomUUID()))).andExpect(status().isCreated());

			runAt("20:00");

			assertThat(pushes.sentTo(device)).singleElement()
				.satisfies(m -> assertThat(m.get("type")).isEqualTo("MEAL_CHECK"));
		}

	}

	ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
		return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + access));
	}

	static MockHttpServletRequestBuilder get(String path) {
		return MockMvcRequestBuilders.get(path);
	}

	static MockHttpServletRequestBuilder post(String path, String json) {
		return MockMvcRequestBuilders.post(path).contentType(MediaType.APPLICATION_JSON).content(json);
	}

	static MockHttpServletRequestBuilder patch(String path, String json) {
		return MockMvcRequestBuilders.patch(path).contentType(MediaType.APPLICATION_JSON).content(json);
	}

	long userIdOf(String token) throws Exception {
		var body = mockMvc.perform(get("/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
			.andReturn()
			.getResponse()
			.getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

}
