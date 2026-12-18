package com.glucomate.record.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.glucomate.record.RecordReadService;
import com.glucomate.record.RecordReadService.InsightInput;
import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

/**
 * insight 모듈이 쓰는 record 공개 서비스: 기간 [from, to)의 식사 · 짝 · 혈당 · 일별 공복 값.
 */
@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("인사이트 입력 (record 공개 서비스)")
class RecordReadServiceTest {

	static final Instant FROM = Instant.parse("2026-12-13T15:00:00Z"); // 서울 12-14 00:00

	static final Instant TO = Instant.parse("2026-12-15T15:00:00Z"); // 서울 12-16 00:00

	@Autowired
	MockMvc mockMvc;

	@Autowired
	RecordReadService service;

	TestUsers users;

	String access;

	long userId;

	@BeforeEach
	void setUp() throws Exception {
		users = new TestUsers(mockMvc);
		access = users.consented();
		userId = me();
	}

	@Test
	@DisplayName("식사와 짝(식전 · 식후 · 상승폭 · 식후 운동), 즐겨찾기 메뉴 이름을 준다")
	void paired() throws Exception {
		glucose("2026-12-15T07:50:00+09:00", 105, "BEFORE_MEAL");
		long meal = meal("2026-12-15T08:00:00+09:00", "BREAKFAST", "제육 덮밥", "HIGH");
		exercise("2026-12-15T08:30:00+09:00");
		glucose("2026-12-15T10:00:00+09:00", 160, "AFTER_MEAL");

		var input = service.insightInput(userId, FROM, TO);

		assertThat(input.meals()).singleElement().satisfies(m -> {
			assertThat(m.id()).isEqualTo(meal);
			assertThat(m.mealType()).isEqualTo("BREAKFAST");
			assertThat(m.eatenAt()).isEqualTo(Instant.parse("2026-12-14T23:00:00Z"));
			assertThat(m.carbsLevel()).isEqualTo("HIGH");
			assertThat(m.carbsG()).isNull();
			assertThat(m.favoriteMenuId()).isNotNull();
			assertThat(m.favoriteMenuName()).isEqualTo("제육 덮밥");
		});
		assertThat(input.pairs()).singleElement().satisfies(p -> {
			assertThat(p.mealId()).isEqualTo(meal);
			assertThat(p.beforeMgDl()).isEqualTo(105);
			assertThat(p.afterMgDl()).isEqualTo(160);
			assertThat(p.riseMgDl()).isEqualTo(55);
			assertThat(p.exerciseAfterMeal()).isTrue();
		});
	}

	@Test
	@DisplayName("혈당 측정과 사용자 타임존의 일별 공복 값(그날 가장 이른 공복)을 준다")
	void readingsAndFasting() throws Exception {
		glucose("2026-12-14T07:00:00+09:00", 110, "FASTING");
		glucose("2026-12-14T07:30:00+09:00", 99, "FASTING");
		glucose("2026-12-14T22:00:00+09:00", 140, "BEDTIME");

		var input = service.insightInput(userId, FROM, TO);

		assertThat(input.readings()).extracting(InsightInput.Reading::valueMgDl, InsightInput.Reading::context)
			.containsExactly(org.assertj.core.groups.Tuple.tuple(110, "FASTING"),
					org.assertj.core.groups.Tuple.tuple(99, "FASTING"),
					org.assertj.core.groups.Tuple.tuple(140, "BEDTIME"));
		assertThat(input.fastingDays()).singleElement().satisfies(day -> {
			assertThat(day.date()).isEqualTo(LocalDate.of(2026, 12, 14));
			assertThat(day.valueMgDl()).isEqualTo(110);
		});
	}

	@Test
	@DisplayName("기간은 from 포함 · to 제외")
	void range() throws Exception {
		glucose("2026-12-14T00:00:00+09:00", 100, "OTHER");
		glucose("2026-12-13T23:59:00+09:00", 101, "OTHER");
		glucose("2026-12-16T00:00:00+09:00", 102, "OTHER");
		meal("2026-12-14T00:00:00+09:00", "SNACK", null, null);
		meal("2026-12-16T00:00:00+09:00", "SNACK", null, null);

		var input = service.insightInput(userId, FROM, TO);

		assertThat(input.readings()).extracting(InsightInput.Reading::valueMgDl).containsExactly(100);
		assertThat(input.meals()).singleElement()
			.satisfies(m -> assertThat(m.eatenAt()).isEqualTo(FROM));
	}

	@Test
	@DisplayName("지운 기록과 다른 사용자의 기록은 빠진다")
	void excluded() throws Exception {
		long meal = meal("2026-12-15T12:00:00+09:00", "LUNCH", "비빔밥", null);
		glucose("2026-12-15T14:00:00+09:00", 150, "AFTER_MEAL");
		long removed = glucose("2026-12-15T16:00:00+09:00", 130, "OTHER");
		remove("/meal-records/" + meal);
		remove("/glucose-records/" + removed);
		access = users.consented();
		glucose("2026-12-15T09:00:00+09:00", 120, "OTHER");

		var input = service.insightInput(userId, FROM, TO);

		assertThat(input.meals()).isEmpty();
		assertThat(input.pairs()).isEmpty();
		assertThat(input.readings()).extracting(InsightInput.Reading::valueMgDl).containsExactly(150);
	}

	@Test
	@DisplayName("그 시각 이후(포함) 지워지지 않은 기록이 있는 사용자를 준다 (전체 재계산 대상)")
	void usersWithRecordsSince() throws Exception {
		long removed = glucose("2026-12-15T09:00:00+09:00", 110, "OTHER");
		var since = Instant.parse("2026-12-15T00:00:00Z");
		assertThat(service.usersWithRecordsSince(since)).contains(userId);

		remove("/glucose-records/" + removed);
		assertThat(service.usersWithRecordsSince(since)).doesNotContain(userId);
		exercise("2026-12-15T09:00:00+09:00");
		assertThat(service.usersWithRecordsSince(since)).contains(userId);
		assertThat(service.usersWithRecordsSince(Instant.parse("2026-12-15T00:00:01Z"))).doesNotContain(userId);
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

	long meal(String at, String mealType, String menu, String carbsLevel) throws Exception {
		return create("/meal-records",
				"{\"clientRequestId\": \"" + UUID.randomUUID() + "\", \"mealType\": \"" + mealType
						+ "\", \"eatenAt\": \"" + at + "\", \"source\": \"APP\""
						+ (menu == null ? "" : ", \"menuText\": \"" + menu + "\"")
						+ (carbsLevel == null ? "" : ", \"carbsLevel\": \"" + carbsLevel + "\"") + "}");
	}

	long exercise(String at) throws Exception {
		return create("/exercise-records", "{\"clientRequestId\": \"" + UUID.randomUUID()
				+ "\", \"kind\": \"WALK\", \"startedAt\": \"" + at + "\", \"durationMin\": 15, \"intensity\": \"LIGHT\"}");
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
