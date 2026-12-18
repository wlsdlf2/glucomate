package com.glucomate.insight;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.glucomate.insight.application.InsightRecomputeService;
import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestClock;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

/**
 * 인사이트 API (19번): 활성 인사이트 목록 · 상세 · 진행도.
 */
@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("인사이트 API")
class InsightApiIntegrationTest {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	TestClock clock;

	@Autowired
	InsightRecomputeService recompute;

	TestUsers users;

	/** 시계를 옮긴 뒤 같은 사용자로 다시 로그인할 때 */
	String socialToken;

	String access;

	long userId;

	@BeforeEach
	void setUp() throws Exception {
		users = new TestUsers(mockMvc);
		socialToken = "fake-" + UUID.randomUUID();
		access = users.consented(socialToken);
		userId = me();
	}

	@Test
	@DisplayName("목록: 유형 · 제목 · 한 줄 요약 · 표본 수 · 기간 · 새로 생김")
	void list() throws Exception {
		mealPairs();
		recompute.recompute(userId);

		perform("/insights").andExpect(status().isOk())
			.andExpect(jsonPath("$.items[?(@.type == 'I-02')].title").value(contains("끼니별 반응")))
			.andExpect(jsonPath("$.items[?(@.type == 'I-02')].headline")
				.value(contains("지난 기록에서는 점심 뒤 혈당이 가장 많이 올랐어요")))
			.andExpect(jsonPath("$.items[?(@.type == 'I-02')].sampleSize").value(contains(10)))
			.andExpect(jsonPath("$.items[?(@.type == 'I-02')].sampleUnit").value(contains("MEAL")))
			.andExpect(jsonPath("$.items[?(@.type == 'I-02')].periodStart").value(contains("2026-11-16")))
			.andExpect(jsonPath("$.items[?(@.type == 'I-02')].periodEnd").value(contains("2026-12-16")))
			.andExpect(jsonPath("$.items[?(@.type == 'I-02')].isNew").value(contains(true)))
			.andExpect(jsonPath("$.items[?(@.type == 'I-05')].sampleUnit").value(contains("READING")));
	}

	@ParameterizedTest(name = "처음 생기고 {0} 뒤 → 새로 생김 {1}")
	@CsvSource({ "PT0S, true", "PT72H, true", "PT72H0.001S, false", "PT96H, false" })
	@DisplayName("처음 생기고 insight.new-badge-days(3일) 정각까지는 새로 생김, 그 뒤로는 아니다")
	void newBadgeUntilThreeDays(Duration elapsed, boolean isNew) throws Exception {
		mealPairs();
		recompute.recompute(userId);
		clock.advance(elapsed);
		access = users.loggedIn(socialToken);

		perform("/insights").andExpect(jsonPath("$.items[?(@.type == 'I-02')].isNew").value(contains(isNew)));
	}

	@Test
	@DisplayName("상세: 비교 그룹(차트 데이터)을 준다")
	void detail() throws Exception {
		mealPairs();
		recompute.recompute(userId);
		long id = jdbc.queryForObject("select id from insights where user_id = ? and type = 'I-02' and is_active",
				Long.class, userId);

		perform("/insights/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(id))
			.andExpect(jsonPath("$.groups[*].key", contains("BREAKFAST", "LUNCH")))
			.andExpect(jsonPath("$.groups[*].label", contains("아침", "점심")))
			.andExpect(jsonPath("$.groups[*].value", contains(40, 60)))
			.andExpect(jsonPath("$.groups[*].count", contains(5, 5)));
	}

	@Test
	@DisplayName("다른 사용자의 인사이트 · 비활성 인사이트 · 없는 ID는 404")
	void notFound() throws Exception {
		mealPairs();
		recompute.recompute(userId);
		long id = jdbc.queryForObject("select id from insights where user_id = ? and type = 'I-02' and is_active",
				Long.class, userId);

		access = users.consented();
		perform("/insights/" + id).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
		perform("/insights/999999999").andExpect(status().isNotFound());
	}

	@Test
	@DisplayName("진행도: 아직 없는 유형마다 남은 기록 수, 있는 유형은 빠진다")
	void progress() throws Exception {
		perform("/insights/progress").andExpect(status().isOk())
			.andExpect(jsonPath("$.items", hasSize(7)))
			.andExpect(jsonPath("$.items[?(@.type == 'I-04')].remaining").value(contains(3)))
			.andExpect(jsonPath("$.items[?(@.type == 'I-05')].remaining").value(contains(20)))
			.andExpect(jsonPath("$.items[?(@.type == 'I-05')].title").value(contains("목표 범위 밖 시간대")));

		mealPairs();
		perform("/insights/progress").andExpect(jsonPath("$.items[*].type", not(hasItem("I-02"))))
			.andExpect(jsonPath("$.items[?(@.type == 'I-01')].remaining").value(contains(10)));
	}

	@Test
	@DisplayName("메뉴 진행도는 가장 많이 먹은 메뉴와 횟수를 준다")
	void menuProgress() throws Exception {
		for (int d = 1; d <= 2; d++) {
			var date = LocalDate.of(2026, 12, 15).minusDays(d);
			glucose("%sT11:50:00+09:00".formatted(date), 100, "BEFORE_MEAL");
			create("/meal-records", "{\"clientRequestId\": \"" + UUID.randomUUID()
					+ "\", \"mealType\": \"LUNCH\", \"eatenAt\": \"%sT12:00:00+09:00\", \"source\": \"APP\", \"menuText\": \"제육덮밥\"}"
						.formatted(date));
			glucose("%sT14:00:00+09:00".formatted(date), 160, "AFTER_MEAL");
		}

		perform("/insights/progress").andExpect(jsonPath("$.items[?(@.type == 'I-04')].remaining").value(contains(1)))
			.andExpect(jsonPath("$.items[?(@.type == 'I-04')].menuName").value(contains("제육덮밥")))
			.andExpect(jsonPath("$.items[?(@.type == 'I-04')].menuCount").value(contains(2)));
	}

	/** 아침(상승 40) · 점심(상승 60) 짝 5일씩 = 측정 20건 */
	void mealPairs() throws Exception {
		for (int d = 1; d <= 5; d++) {
			var date = LocalDate.of(2026, 12, 15).minusDays(d);
			pair(date, "BREAKFAST", 8, 40);
			pair(date, "LUNCH", 12, 60);
		}
	}

	void pair(LocalDate date, String mealType, int hour, int rise) throws Exception {
		glucose("%sT%02d:50:00+09:00".formatted(date, hour - 1), 100, "BEFORE_MEAL");
		create("/meal-records", "{\"clientRequestId\": \"" + UUID.randomUUID() + "\", \"mealType\": \"" + mealType
				+ "\", \"eatenAt\": \"%sT%02d:00:00+09:00\", \"source\": \"APP\"}".formatted(date, hour));
		glucose("%sT%02d:00:00+09:00".formatted(date, hour + 2), 100 + rise, "AFTER_MEAL");
	}

	ResultActions perform(String path) throws Exception {
		return mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + access));
	}

	long me() throws Exception {
		var body = perform("/users/me").andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

	void glucose(String at, int value, String context) throws Exception {
		create("/glucose-records", "{\"clientRequestId\": \"" + UUID.randomUUID() + "\", \"valueMgDl\": " + value
				+ ", \"measuredAt\": \"" + at + "\", \"context\": \"" + context + "\"}");
	}

	void create(String path, String json) throws Exception {
		mockMvc
			.perform(post(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json))
			.andExpect(status().isCreated());
	}

}
