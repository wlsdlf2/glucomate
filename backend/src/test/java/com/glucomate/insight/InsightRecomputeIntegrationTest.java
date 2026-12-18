package com.glucomate.insight;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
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
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;

import com.glucomate.insight.application.InsightRecomputeService;
import com.glucomate.insight.store.RecomputeRequests;
import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestClock;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

/**
 * 인사이트 저장 · 재계산 (18번): 기록 이벤트 → 사용자당 요청 한 줄 → 첫 요청 30초 뒤 한 번 계산 → 바뀐 것만 저장하고
 * InsightUpdated 발행. 주기 작업은 테스트에서 꺼 두고 같은 메서드를 직접 부른다.
 */
@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
@DisplayName("인사이트 저장 · 재계산")
class InsightRecomputeIntegrationTest {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	TestClock clock;

	@Autowired
	ApplicationEvents events;

	@Autowired
	InsightRecomputeService recompute;

	@Autowired
	RecomputeRequests requests;

	TestUsers users;

	String access;

	long userId;

	@BeforeEach
	void setUp() throws Exception {
		users = new TestUsers(mockMvc);
		access = users.consented();
		userId = me();
		// 다른 테스트가 남긴 요청이 runDue 결과에 섞이지 않게
		jdbc.update("delete from insight_recompute_requests");
	}

	@Test
	@DisplayName("기록이 두 번 와도 요청은 한 줄이고, 첫 요청 30초 전에는 계산하지 않고 30초가 지나면 한 번 계산한다")
	void debounced() throws Exception {
		glucose("2026-12-15T09:00:00+09:00", 110, "OTHER");
		awaitRequest();
		clock.advance(Duration.ofSeconds(10));
		glucose("2026-12-15T10:00:00+09:00", 120, "OTHER");
		Awaitility.await()
			.atMost(Duration.ofSeconds(5))
			.until(() -> !lastRequestedAt().equals(requestedAt()));

		clock.advance(Duration.ofSeconds(19));
		assertThat(recompute.runDue()).isZero();
		clock.advance(Duration.ofSeconds(1));
		assertThat(recompute.runDue()).isEqualTo(1);
		assertThat(requestCount()).isZero();
		assertThat(recompute.runDue()).isZero();
	}

	@Test
	@DisplayName("계산하는 사이 새 요청이 오면 줄을 남기고, 그 요청 시각부터 다시 30초를 센다")
	void requestedWhileComputing() {
		var t1 = clock.instant();
		requests.request(userId, t1);
		clock.advance(Duration.ofSeconds(30));
		var claim = requests.claimDue(clock.instant().minusSeconds(30)).orElseThrow();
		var t2 = clock.instant();
		requests.request(userId, t2);

		assertThat(requests.finish(claim)).isFalse();
		assertThat(requestedAt()).isEqualTo(t2);
		assertThat(requests.claimDue(t2.minusSeconds(1))).isEmpty();
		assertThat(requests.claimDue(t2)).isPresent();
	}

	@Test
	@DisplayName("조건을 넘으면 인사이트가 생기고 InsightUpdated를 발행한다, 다시 계산해도 같으면 새로 저장 · 발행하지 않는다")
	void created() throws Exception {
		pairs("BREAKFAST", 8, 5, 40);
		pairs("LUNCH", 12, 5, 60);

		recompute.recompute(userId);

		assertThat(activeSubjects("I-02")).containsExactly("MEAL_TYPE");
		assertThat(updated("I-02")).isEqualTo(1);
		var headline = jdbc.queryForObject(
				"select headline from insights where user_id = ? and type = 'I-02' and is_active", String.class, userId);
		assertThat(headline).isEqualTo("지난 기록에서는 점심 뒤 혈당이 가장 많이 올랐어요");

		recompute.recompute(userId);
		assertThat(updated("I-02")).isEqualTo(1);
		assertThat(jdbc.queryForObject("select count(*) from insights where user_id = ? and type = 'I-02'", Integer.class,
				userId)).isEqualTo(1);
	}

	@Test
	@DisplayName("기록을 지워 조건이 깨지면 인사이트가 비활성된다")
	void deactivated() throws Exception {
		var breakfasts = pairs("BREAKFAST", 8, 5, 40);
		pairs("LUNCH", 12, 5, 60);
		recompute.recompute(userId);

		remove("/meal-records/" + breakfasts.getFirst());
		recompute.recompute(userId);

		assertThat(activeSubjects("I-02")).isEmpty();
	}

	@Test
	@DisplayName("값이 바뀌면 이전 결과는 비활성, 새 결과를 저장하고 처음 생긴 시각은 그대로 둔다")
	void changed() throws Exception {
		pairs("BREAKFAST", 8, 5, 40);
		pairs("LUNCH", 12, 5, 60);
		recompute.recompute(userId);
		var firstActivated = activatedAt();

		// Access 토큰(30분)이 만료되지 않을 만큼만
		clock.advance(Duration.ofMinutes(1));
		pairs("DINNER", 19, 5, 90);
		recompute.recompute(userId);

		assertThat(updated("I-02")).isEqualTo(2);
		assertThat(activatedAt()).isEqualTo(firstActivated);
		assertThat(jdbc.queryForObject("select count(*) from insights where user_id = ? and type = 'I-02'", Integer.class,
				userId)).isEqualTo(2);
	}

	@Test
	@DisplayName("기록이 30일 밖으로 밀려나면 하루 1회 전체 재계산에서 인사이트가 사라진다")
	void aged() throws Exception {
		pairs("BREAKFAST", 8, 5, 40);
		pairs("LUNCH", 12, 5, 60);
		recompute.recompute(userId);

		clock.advance(Duration.ofDays(40));
		recompute.enqueueAll();
		clock.advance(Duration.ofSeconds(30));
		recompute.runDue();

		assertThat(activeSubjects("I-02")).isEmpty();
	}

	/** n일치 짝: 매일 hour시 식사, 10분 전 식전 100, 2시간 뒤 식후 100 + rise. 식사 ID 목록 */
	List<Long> pairs(String mealType, int hour, int days, int rise) throws Exception {
		var ids = new ArrayList<Long>();
		for (int d = 1; d <= days; d++) {
			var date = LocalDate.of(2026, 12, 15).minusDays(d);
			glucose("%sT%02d:50:00+09:00".formatted(date, hour - 1), 100, "BEFORE_MEAL");
			ids.add(create("/meal-records", "{\"clientRequestId\": \"" + UUID.randomUUID() + "\", \"mealType\": \""
					+ mealType + "\", \"eatenAt\": \"%sT%02d:00:00+09:00\", \"source\": \"APP\"}".formatted(date, hour)));
			glucose("%sT%02d:00:00+09:00".formatted(date, hour + 2), 100 + rise, "AFTER_MEAL");
		}
		return ids;
	}

	void awaitRequest() {
		Awaitility.await().atMost(Duration.ofSeconds(5)).until(() -> requestCount() == 1);
	}

	int requestCount() {
		return jdbc.queryForObject("select count(*) from insight_recompute_requests where user_id = ?", Integer.class,
				userId);
	}

	Instant requestedAt() {
		return jdbc.queryForObject("select requested_at from insight_recompute_requests where user_id = ?",
				Instant.class, userId);
	}

	Instant lastRequestedAt() {
		return jdbc.queryForObject("select last_requested_at from insight_recompute_requests where user_id = ?",
				Instant.class, userId);
	}

	Instant activatedAt() {
		return jdbc.queryForObject(
				"select activated_at from insights where user_id = ? and type = 'I-02' and is_active", Instant.class,
				userId);
	}

	List<String> activeSubjects(String type) {
		return jdbc.queryForList("select subject_key from insights where user_id = ? and type = ? and is_active",
				String.class, userId, type);
	}

	long updated(String type) {
		return events.stream(InsightUpdated.class).filter(e -> e.userId() == userId && e.type().equals(type)).count();
	}

	long me() throws Exception {
		var body = mockMvc.perform(get("/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

	long glucose(String at, int value, String context) throws Exception {
		return create("/glucose-records", "{\"clientRequestId\": \"" + UUID.randomUUID() + "\", \"valueMgDl\": " + value
				+ ", \"measuredAt\": \"" + at + "\", \"context\": \"" + context + "\"}");
	}

	long create(String path, String json) throws Exception {
		var body = mockMvc
			.perform(post(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

	void remove(String path) throws Exception {
		mockMvc.perform(delete(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
			.andExpect(status().isNoContent());
	}

}
