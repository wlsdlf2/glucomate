package com.glucomate.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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

import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

/** 탈퇴 · 데이터 파기 (docs/phase5-issues.md 46번). 시각은 TestClock 기본값 2026-12-16T00:00Z */
@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("탈퇴")
class WithdrawalIntegrationTest {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	String social;

	String access;

	long userId;

	@BeforeEach
	void setUp() throws Exception {
		social = "fake-" + UUID.randomUUID();
		access = new TestUsers(mockMvc).consented(social);
		userId = userIdOf(access);
	}

	@Test
	@DisplayName("사용자 데이터가 있는 모든 표에서 그 사용자의 행이 바로 사라지고, 다른 사용자의 행은 그대로다")
	void purgesEveryTable() throws Exception {
		fill(access, userId);
		var other = new TestUsers(mockMvc).consented();
		long otherId = userIdOf(other);
		fill(other, otherId);
		// 새 표를 만들고 여기 채우지 않으면 실패한다: fill()과 그 모듈의 탈퇴 처리에 함께 추가할 것
		assertThat(rows(userId)).allSatisfy((table, count) -> assertThat(count).as(table).isPositive());
		var otherBefore = rows(otherId);

		perform(access, MockMvcRequestBuilders.delete("/users/me")).andExpect(status().isNoContent());

		assertThat(rows(userId)).allSatisfy((table, count) -> assertThat(count).as(table).isZero());
		assertThat(jdbc.queryForObject("select count(*) from users where id = ?", Long.class, userId)).isZero();
		assertThat(rows(otherId)).isEqualTo(otherBefore);
	}

	@Test
	@DisplayName("끝난 이벤트 · 기다리는 이벤트 기록에도 그 사용자가 남지 않는다")
	void purgesEvents() throws Exception {
		fill(access, userId);
		assertThat(events(userId)).isPositive();

		perform(access, MockMvcRequestBuilders.delete("/users/me")).andExpect(status().isNoContent());

		assertThat(events(userId)).isZero();
	}

	@Test
	@DisplayName("탈퇴한 뒤 남은 Access 토큰은 401 UNAUTHORIZED (동의 화면 경로 포함), Refresh도 쓸 수 없다")
	void tokensStopWorking() throws Exception {
		var body = login();
		var refresh = JsonPath.<String>read(body, "$.refreshToken");

		perform(access, MockMvcRequestBuilders.delete("/users/me")).andExpect(status().isNoContent());

		for (var path : List.of("/users/me", "/users/me/consents", "/wallet")) {
			perform(access, MockMvcRequestBuilders.get(path)).andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
		}
		perform(access, MockMvcRequestBuilders.delete("/users/me")).andExpect(status().isUnauthorized());
		mockMvc.perform(json(MockMvcRequestBuilders.post("/auth/refresh"), "{\"refreshToken\": \"" + refresh + "\"}"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	@DisplayName("같은 소셜 계정으로 다시 로그인하면 새 사용자로 시작한다")
	void signUpAgain() throws Exception {
		perform(access, MockMvcRequestBuilders.delete("/users/me")).andExpect(status().isNoContent());

		var again = JsonPath.<String>read(login(), "$.accessToken");

		perform(again, MockMvcRequestBuilders.get("/users/me/consents")).andExpect(status().isOk())
			.andExpect(jsonPath("$.requiredCompleted").value(false));
	}

	@Test
	@DisplayName("필수 동의를 마치지 않았어도 탈퇴할 수 있다")
	void beforeConsent() throws Exception {
		var loggedIn = new TestUsers(mockMvc).loggedIn();

		perform(loggedIn, MockMvcRequestBuilders.delete("/users/me")).andExpect(status().isNoContent());
	}

	/** user_id 열이 있는 표마다 그 사용자의 행 수 */
	Map<String, Long> rows(long user) {
		var counts = new LinkedHashMap<String, Long>();
		for (var table : jdbc.queryForList("""
				select c.table_name from information_schema.columns c
				join information_schema.tables t on t.table_name = c.table_name and t.table_schema = c.table_schema
				where c.column_name = 'user_id' and c.table_schema = 'public' and t.table_type = 'BASE TABLE'
				order by 1""", String.class)) {
			counts.put(table, jdbc.queryForObject("select count(*) from " + table + " where user_id = ?", Long.class, user));
		}
		return counts;
	}

	long events(long user) {
		return jdbc.queryForObject("select count(*) from event_publication where serialized_event::jsonb ->> 'userId' = ?",
				Long.class, String.valueOf(user));
	}

	/** 모든 표에 한 줄 이상 */
	void fill(String token, long user) throws Exception {
		perform(token, json(MockMvcRequestBuilders.post("/glucose-records"), """
				{"clientRequestId": "%s", "valueMgDl": 101, "measuredAt": "2026-12-15T21:00:00Z", "context": "FASTING"}"""
			.formatted(UUID.randomUUID()))).andExpect(status().isCreated());
		perform(token, json(MockMvcRequestBuilders.post("/meal-records"), """
				{"clientRequestId": "%s", "mealType": "BREAKFAST", "eatenAt": "2026-12-15T21:30:00Z", "menuText": "토스트"}"""
			.formatted(UUID.randomUUID()))).andExpect(status().isCreated());
		perform(token, json(MockMvcRequestBuilders.post("/glucose-records"), """
				{"clientRequestId": "%s", "valueMgDl": 141, "measuredAt": "2026-12-15T23:30:00Z", "context": "AFTER_MEAL"}"""
			.formatted(UUID.randomUUID()))).andExpect(status().isCreated());
		// 식후 알림 시각이 아직 지나지 않은 식사 (예약이 생김)
		perform(token, json(MockMvcRequestBuilders.post("/meal-records"), """
				{"clientRequestId": "%s", "mealType": "SNACK", "eatenAt": "2026-12-15T23:50:00Z", "menuText": "사과"}"""
			.formatted(UUID.randomUUID()))).andExpect(status().isCreated());
		perform(token, json(MockMvcRequestBuilders.post("/exercise-records"), """
				{"clientRequestId": "%s", "kind": "WALK", "startedAt": "2026-12-15T22:00:00Z", "durationMin": 20, "intensity": "LIGHT"}"""
			.formatted(UUID.randomUUID()))).andExpect(status().isCreated());
		var schedule = perform(token, json(MockMvcRequestBuilders.post("/medication-schedules"),
				"{\"slot\": \"BEDTIME\", \"labels\": [], \"repeat\": \"DAILY\", \"daysOfWeek\": []}"))
			.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		perform(token, json(MockMvcRequestBuilders.put("/medication-logs"), """
				{"scheduleId": %s, "date": "2026-12-16", "status": "TAKEN", "source": "HOME"}"""
			.formatted(JsonPath.<Object>read(schedule, "$.id")))).andExpect(status().isOk());
		perform(token, json(MockMvcRequestBuilders.post("/device-tokens"),
				"{\"platform\": \"ANDROID\", \"token\": \"tok-" + UUID.randomUUID() + "\"}"))
			.andExpect(status().isNoContent());
		perform(token, json(MockMvcRequestBuilders.patch("/notification-settings"),
				"{\"items\": [{\"type\": \"FASTING\", \"enabled\": false}]}")).andExpect(status().isOk());
		// 기록 이벤트의 비동기 처리(별사탕 · 식후 알림 예약 · 인사이트 요청)를 기다린다
		Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> jdbc.queryForObject("""
				select count(*) from event_publication
				where completion_date is null and serialized_event::jsonb ->> 'userId' = ?""", Long.class,
				String.valueOf(user)) == 0);
		jdbc.update("""
				insert into insights (user_id, type, subject_key, headline, payload, sample_size, period_start, period_end,
				  is_active, activated_at, computed_at)
				values (?, 'I-01', 'ALL', '제목', '{}', 5, '2026-12-01', '2026-12-16', true, now(), now())""", user);
		var mission = jdbc.queryForObject("""
				insert into user_missions (user_id, template_code, title, reason, status, target_count, suggested_on,
				  created_at, updated_at)
				values (?, 'M-01', '실험', '이유', 'SUGGESTED', 3, '2026-12-16', now(), now()) returning id""", Long.class, user);
		jdbc.update("""
				insert into mission_attempts (user_mission_id, local_date, record_type, record_id, performed_at, created_at)
				values (?, '2026-12-16', 'MEAL', 1, now(), now())""", mission);
		jdbc.update("""
				insert into user_items (user_id, item_code, ledger_id, acquired_at)
				select ?, (select min(code) from room_items), min(id), now() from reward_ledger where user_id = ?""", user, user);
		jdbc.update("""
				insert into room_placements (user_id, slot, item_code, updated_at)
				select ?, 'DESK', min(code), now() from room_items""", user);
		jdbc.update("""
				insert into notification_logs (user_id, type, dedup_key, status, scheduled_at, created_at)
				values (?, 'FASTING', 'FASTING:x', 'SENT', now(), now())""", user);
		jdbc.update("insert into comeback_checks (user_id, checked_at) values (?, now())", user);
		jdbc.update("""
				insert into notification_frequencies (user_id, alarm_key, level, adjusted_at)
				values (?, 'FASTING', 'HALF', now())""", user);
	}

	String login() throws Exception {
		return mockMvc.perform(json(MockMvcRequestBuilders.post("/auth/kakao/login"), "{\"socialToken\": \"" + social + "\"}"))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
	}

	long userIdOf(String token) throws Exception {
		var body = perform(token, MockMvcRequestBuilders.get("/users/me")).andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

	ResultActions perform(String token, MockHttpServletRequestBuilder request) throws Exception {
		return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
	}

	static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
		return request.contentType(MediaType.APPLICATION_JSON).content(body);
	}

}
