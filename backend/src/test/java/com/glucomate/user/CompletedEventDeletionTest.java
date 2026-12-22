package com.glucomate.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.UUID;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

/** 다른 테스트는 처리가 끝났는지 보려고 이벤트를 남긴다(update). 여기서만 운영 설정(delete)으로 돌린다 */
@IntegrationTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "spring.modulith.events.completion-mode=delete")
@DisplayName("끝난 이벤트 지우기 (운영 설정)")
class CompletedEventDeletionTest {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Test
	@DisplayName("비동기 처리가 끝나면 이벤트 기록이 남지 않고, 탈퇴도 된다")
	void completedEventsAreDeleted() throws Exception {
		var bearer = "Bearer " + new TestUsers(mockMvc).consented();
		var me = mockMvc.perform(get("/users/me").header(HttpHeaders.AUTHORIZATION, bearer))
			.andReturn().getResponse().getContentAsString();
		long userId = JsonPath.<Number>read(me, "$.id").longValue();

		mockMvc.perform(post("/glucose-records").header(HttpHeaders.AUTHORIZATION, bearer)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"clientRequestId": "%s", "valueMgDl": 101, "measuredAt": "2026-12-15T21:00:00Z", "context": "FASTING"}"""
					.formatted(UUID.randomUUID())))
			.andExpect(status().isCreated());

		// 별사탕이 지급됐으면(시작 선물 + 공복) 리스너가 실제로 돈 것
		Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
			assertThat(count("select count(*) from reward_ledger where user_id = ?", userId)).isEqualTo(2);
			assertThat(count("select count(*) from event_publication where serialized_event::jsonb ->> 'userId' = ?",
					String.valueOf(userId))).isZero();
		});

		mockMvc.perform(delete("/users/me").header(HttpHeaders.AUTHORIZATION, bearer)).andExpect(status().isNoContent());
		assertThat(count("select count(*) from users where id = ?", userId)).isZero();
	}

	long count(String sql, Object arg) {
		return jdbc.queryForObject(sql, Long.class, arg);
	}

}
