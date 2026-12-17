package com.glucomate.record.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.glucomate.record.GlucoseRecorded;
import com.glucomate.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
@ExtendWith(OutputCaptureExtension.class)
@DisplayName("혈당 기록 멱등 (clientRequestId)")
class GlucoseRecordIdempotencyTest {

	static final String MEASURED_AT = "2026-12-16T08:30:00+09:00";

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	ApplicationEvents events;

	@Test
	@DisplayName("같은 키 + 같은 내용을 다시 보내면 200이고 기존 기록을 돌려준다 (1건)")
	void sameContent() throws Exception {
		var access = consentedUser();
		var key = UUID.randomUUID();
		var first = idOf(postGlucose(access, body(key, 168, MEASURED_AT, "저녁 후", null))
				.andExpect(status().isCreated()));

		postGlucose(access, body(key, 168, MEASURED_AT, "저녁 후", null))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(first))
				.andExpect(jsonPath("$.valueMgDl").value(168));

		assertThat(countByKey(key)).isEqualTo(1);
	}

	@Test
	@DisplayName("시각 표기만 다르고(+09:00 · Z) 같은 순간이면 같은 내용으로 본다")
	void sameInstantDifferentOffset() throws Exception {
		var access = consentedUser();
		var key = UUID.randomUUID();
		var first = idOf(postGlucose(access, body(key, 168, MEASURED_AT, null, null)).andExpect(status().isCreated()));

		postGlucose(access, body(key, 168, "2026-12-15T23:30:00Z", null, null))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(first));
	}

	@Test
	@DisplayName("다시 보낸 요청은 GlucoseRecorded를 또 발행하지 않는다")
	void noDuplicateEvent() throws Exception {
		var access = consentedUser();
		var key = UUID.randomUUID();
		postGlucose(access, body(key, 168, MEASURED_AT, null, null)).andExpect(status().isCreated());

		postGlucose(access, body(key, 168, MEASURED_AT, null, null)).andExpect(status().isOk());

		assertThat(events.stream(GlucoseRecorded.class)).hasSize(1);
	}

	@Test
	@DisplayName("같은 키 + 다른 수치면 409 IDEMPOTENCY_KEY_CONFLICT이고 기존 기록은 그대로다")
	void differentValue() throws Exception {
		var access = consentedUser();
		var key = UUID.randomUUID();
		postGlucose(access, body(key, 168, MEASURED_AT, null, null)).andExpect(status().isCreated());

		postGlucose(access, body(key, 170, MEASURED_AT, null, null))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_CONFLICT"));

		assertThat(jdbc.queryForObject("select value_mg_dl from glucose_records where client_request_id = ?",
				Integer.class, key)).isEqualTo(168);
	}

	@Test
	@DisplayName("같은 키 + 메모만 달라도 409")
	void differentMemo() throws Exception {
		var access = consentedUser();
		var key = UUID.randomUUID();
		postGlucose(access, body(key, 168, MEASURED_AT, "저녁 후", null)).andExpect(status().isCreated());

		postGlucose(access, body(key, 168, MEASURED_AT, null, null))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_CONFLICT"));
	}

	@Test
	@DisplayName("같은 키 + 기기 입력 시각(recordedAt)이 다르면 409")
	void differentRecordedAt() throws Exception {
		var access = consentedUser();
		var key = UUID.randomUUID();
		postGlucose(access, body(key, 168, MEASURED_AT, null, "2026-12-16T08:31:00+09:00"))
				.andExpect(status().isCreated());

		postGlucose(access, body(key, 168, MEASURED_AT, null, "2026-12-16T08:40:00+09:00"))
				.andExpect(status().isConflict());
	}

	@Test
	@DisplayName("409 응답과 로그에 혈당 수치 · 메모가 남지 않는다")
	void conflictHasNoHealthData(CapturedOutput output) throws Exception {
		var access = consentedUser();
		var key = UUID.randomUUID();
		postGlucose(access, body(key, 168, MEASURED_AT, null, null)).andExpect(status().isCreated());
		int start = output.getAll().length();

		var response = postGlucose(access, body(key, 487, MEASURED_AT, "비밀메모-K2P", null))
				.andExpect(status().isConflict())
				.andReturn().getResponse().getContentAsString();

		assertThat(response).doesNotContain("487").doesNotContain("168").doesNotContain("비밀메모-K2P");
		assertThat(output.getAll().substring(start)).doesNotContain("487").doesNotContain("비밀메모-K2P");
	}

	@Test
	@DisplayName("다른 사용자가 같은 키를 쓰면 별개 기록으로 저장한다 (201)")
	void otherUserSameKey() throws Exception {
		var key = UUID.randomUUID();
		var first = idOf(postGlucose(consentedUser(), body(key, 168, MEASURED_AT, null, null))
				.andExpect(status().isCreated()));

		var second = idOf(postGlucose(consentedUser(), body(key, 168, MEASURED_AT, null, null))
				.andExpect(status().isCreated()));

		assertThat(second).isNotEqualTo(first);
		assertThat(countByKey(key)).isEqualTo(2);
	}

	@Test
	@DisplayName("같은 요청을 동시에 10번 보내도 1건만 저장되고, 201은 하나 · 나머지는 200으로 같은 기록을 돌려준다")
	void concurrentRetries() throws Exception {
		var access = consentedUser();
		var key = UUID.randomUUID();
		var json = body(key, 168, MEASURED_AT, null, null);
		var ready = new CountDownLatch(1);
		var responses = new ArrayList<Future<MockHttpServletResponse>>();

		try (var executor = Executors.newFixedThreadPool(10)) {
			for (int i = 0; i < 10; i++) {
				responses.add(executor.submit(() -> {
					ready.await();
					return postGlucose(access, json).andReturn().getResponse();
				}));
			}
			ready.countDown();
		}

		var statuses = new ArrayList<Integer>();
		var ids = new ArrayList<Long>();
		for (var future : responses) {
			var response = future.get();
			statuses.add(response.getStatus());
			ids.add(((Number) JsonPath.read(response.getContentAsString(), "$.id")).longValue());
		}
		assertThat(statuses).containsOnly(201, 200).filteredOn(s -> s == 201).hasSize(1);
		assertThat(ids).containsOnly(ids.getFirst());
		assertThat(countByKey(key)).isEqualTo(1);
		assertThat(events.stream(GlucoseRecorded.class)).hasSize(1);
	}

	static String body(UUID key, int value, String measuredAt, String memo, String recordedAt) {
		return "{\"clientRequestId\": \"" + key + "\", \"valueMgDl\": " + value + ", \"measuredAt\": \"" + measuredAt
				+ "\", \"context\": \"AFTER_MEAL\"" + (memo == null ? "" : ", \"memo\": \"" + memo + "\"")
				+ (recordedAt == null ? "" : ", \"recordedAt\": \"" + recordedAt + "\"") + "}";
	}

	ResultActions postGlucose(String access, String json) throws Exception {
		return mockMvc.perform(post("/glucose-records").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json));
	}

	static long idOf(ResultActions result) throws Exception {
		return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	int countByKey(UUID key) {
		return jdbc.queryForObject("select count(*) from glucose_records where client_request_id = ?", Integer.class,
				key);
	}

	String consentedUser() throws Exception {
		var login = mockMvc.perform(post("/auth/kakao/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"socialToken\": \"fake-" + UUID.randomUUID() + "\"}"))
				.andReturn().getResponse().getContentAsString();
		String access = JsonPath.read(login, "$.accessToken");
		var consents = String.join(", ", item("AGE_14_OR_OLDER"), item("TERMS"), item("PRIVACY"),
				item("SENSITIVE_HEALTH"));
		mockMvc.perform(post("/users/me/consents").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"consents\": [" + consents + "]}"))
				.andExpect(status().isOk());
		return access;
	}

	static String item(String type) {
		return "{\"type\": \"" + type + "\", \"version\": \"2026-12\", \"agreed\": true}";
	}

}
