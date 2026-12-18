package com.glucomate.record.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

/**
 * 기록 목록 조회: 기간(from 포함 · to 제외) + 커서 페이지네이션, 최신순. 혈당으로 자세히 확인하고, 식사 · 운동은
 * 같은 구현을 쓰므로 공통 테스트에서 기간만 확인한다.
 */
@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("혈당 기록 목록 조회")
class GlucoseRecordQueryTest {

	/** 서울 12월 15일 하루 */
	static final String FROM = "2026-12-15T00:00:00+09:00";

	static final String TO = "2026-12-16T00:00:00+09:00";

	@Autowired
	MockMvc mockMvc;

	TestUsers users;

	@BeforeEach
	void setUpUsers() {
		users = new TestUsers(mockMvc);
	}

	@Test
	@DisplayName("기간 안의 기록만 최신순으로 준다: from 시각은 포함, to 시각은 제외")
	void periodBoundaries() throws Exception {
		var access = users.consented();
		record(access, "2026-12-14T23:59:59+09:00");
		long atFrom = record(access, FROM);
		long middle = record(access, "2026-12-15T12:00:00+09:00");
		long lastSecond = record(access, "2026-12-15T23:59:59+09:00");
		record(access, TO);

		list(access, request()).andExpect(status().isOk())
			.andExpect(jsonPath("$.items[*].id").value(contains((int) lastSecond, (int) middle, (int) atFrom)))
			.andExpect(jsonPath("$.nextCursor").value(nullValue()));
	}

	@Test
	@DisplayName("측정 시각이 같으면 나중에 저장한 기록(ID가 큰 것)이 먼저")
	void sameTimeById() throws Exception {
		var access = users.consented();
		long first = record(access, "2026-12-15T12:00:00+09:00");
		long second = record(access, "2026-12-15T12:00:00+09:00");

		list(access, request()).andExpect(jsonPath("$.items[*].id").value(contains((int) second, (int) first)));
	}

	@Test
	@DisplayName("항목에는 저장한 값 · version · 안내 코드가 있고 시각은 UTC")
	void itemShape() throws Exception {
		var access = users.consented();
		postGlucose(access, GlucoseRecordIntegrationTest.body(UUID.randomUUID(), 65, "2026-12-15T08:30:00+09:00",
				"FASTING", "아침"))
			.andExpect(status().isCreated());

		list(access, request()).andExpect(jsonPath("$.items[0].valueMgDl").value(65))
			.andExpect(jsonPath("$.items[0].measuredAt").value("2026-12-14T23:30:00Z"))
			.andExpect(jsonPath("$.items[0].context").value("FASTING"))
			.andExpect(jsonPath("$.items[0].memo").value("아침"))
			.andExpect(jsonPath("$.items[0].safetyNotice").value("LOW_GLUCOSE"))
			.andExpect(jsonPath("$.items[0].version").value(0));
	}

	@Nested
	@DisplayName("페이지")
	class Paging {

		@Test
		@DisplayName("size=2로 5건을 읽으면 2 · 2 · 1건으로 나뉘고, 빠지거나 겹치는 기록이 없다")
		void pages() throws Exception {
			var access = users.consented();
			var all = new ArrayList<Integer>();
			for (int hour = 10; hour <= 14; hour++) {
				all.addFirst((int) record(access, "2026-12-15T" + hour + ":00:00+09:00"));
			}

			var first = list(access, request().param("size", "2")).andExpect(jsonPath("$.items.length()").value(2));
			var second = list(access, request().param("size", "2").param("cursor", nextCursorOf(first)))
				.andExpect(jsonPath("$.items.length()").value(2));
			var third = list(access, request().param("size", "2").param("cursor", nextCursorOf(second)))
				.andExpect(jsonPath("$.items.length()").value(1))
				.andExpect(jsonPath("$.nextCursor").value(nullValue()));

			var read = new ArrayList<Integer>();
			read.addAll(idsOf(first));
			read.addAll(idsOf(second));
			read.addAll(idsOf(third));
			assertThat(read).isEqualTo(all);
		}

		@Test
		@DisplayName("다음 페이지를 읽기 전에 더 최근 기록이 추가돼도 다음 페이지는 이어서 나온다 (겹침 없음)")
		void newRecordBetweenPages() throws Exception {
			var access = users.consented();
			long older = record(access, "2026-12-15T10:00:00+09:00");
			long newer = record(access, "2026-12-15T11:00:00+09:00");
			var first = list(access, request().param("size", "1"))
				.andExpect(jsonPath("$.items[*].id").value(contains((int) newer)));

			record(access, "2026-12-15T12:00:00+09:00");

			list(access, request().param("size", "1").param("cursor", nextCursorOf(first)))
				.andExpect(jsonPath("$.items[*].id").value(contains((int) older)));
		}

		@Test
		@DisplayName("size를 보내지 않으면 20건씩")
		void defaultSize() throws Exception {
			var access = users.consented();
			for (int minute = 0; minute < 21; minute++) {
				record(access, "2026-12-15T12:%02d:00+09:00".formatted(minute));
			}

			list(access, request()).andExpect(jsonPath("$.items.length()").value(20))
				.andExpect(jsonPath("$.nextCursor").isString());
		}

		@Test
		@DisplayName("삭제한 기록은 페이지에서 빠진다")
		void deletedExcluded() throws Exception {
			var access = users.consented();
			long kept = record(access, "2026-12-15T10:00:00+09:00");
			long deleted = record(access, "2026-12-15T11:00:00+09:00");
			mockMvc.perform(delete("/glucose-records/" + deleted)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + access)).andExpect(status().isNoContent());

			list(access, request()).andExpect(jsonPath("$.items[*].id").value(contains((int) kept)));
		}

	}

	@Nested
	@DisplayName("조회 조건 검증")
	class Validation {

		@Test
		@DisplayName("from · to가 없으면 400 VALIDATION_FAILED")
		void missingPeriod() throws Exception {
			list(users.consented(), get("/glucose-records")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
		}

		@Test
		@DisplayName("시각 형식이 틀리면 400 VALIDATION_FAILED")
		void badFormat() throws Exception {
			list(users.consented(), get("/glucose-records").param("from", "2026-12-15").param("to", TO))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
		}

		@Test
		@DisplayName("to가 from과 같으면 400이고 errors 항목은 to")
		void emptyPeriod() throws Exception {
			list(users.consented(), get("/glucose-records").param("from", FROM).param("to", FROM))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("to"))
				.andExpect(jsonPath("$.errors[0].code").value("VALIDATION_FAILED"));
		}

		@Test
		@DisplayName("size가 0이거나 101이면 400이고 errors 항목은 size")
		void sizeOutOfRange() throws Exception {
			var access = users.consented();
			list(access, request().param("size", "0")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("size"));
			list(access, request().param("size", "101")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("size"));
		}

		@Test
		@DisplayName("서버가 내려주지 않은 커서면 400이고 errors 항목은 cursor")
		void badCursor() throws Exception {
			list(users.consented(), request().param("cursor", "!!!")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("cursor"));
		}

	}

	MockHttpServletRequestBuilder request() {
		return get("/glucose-records").param("from", FROM).param("to", TO);
	}

	ResultActions list(String access, MockHttpServletRequestBuilder request) throws Exception {
		return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + access));
	}

	long record(String access, String measuredAt) throws Exception {
		var response = postGlucose(access,
				GlucoseRecordIntegrationTest.body(UUID.randomUUID(), 120, measuredAt, "OTHER", null))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return ((Number) JsonPath.read(response, "$.id")).longValue();
	}

	ResultActions postGlucose(String access, String json) throws Exception {
		return mockMvc.perform(post("/glucose-records").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON)
			.content(json));
	}

	static String nextCursorOf(ResultActions result) throws Exception {
		return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.nextCursor");
	}

	static List<Integer> idsOf(ResultActions result) throws Exception {
		return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.items[*].id");
	}

}
