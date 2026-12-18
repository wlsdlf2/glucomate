package com.glucomate.insight;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

import com.glucomate.insight.application.InsightRecomputeService;
import com.glucomate.insight.store.RecomputeRequests;
import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestClock;
import com.glucomate.support.TestUsers;
import com.glucomate.user.UserService;
import com.jayway.jsonpath.JsonPath;

/**
 * 한 사용자의 재계산이 실패해도 다른 사용자는 계산되고, 실패한 요청은 간격을 늘려 가며 뒤로 미룬다.
 */
@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("인사이트 재계산 실패")
class InsightRecomputeFailureTest {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	TestClock clock;

	@Autowired
	InsightRecomputeService recompute;

	@Autowired
	RecomputeRequests requests;

	@MockitoSpyBean
	UserService users;

	long failing;

	long healthy;

	@BeforeEach
	void setUp() throws Exception {
		var testUsers = new TestUsers(mockMvc);
		failing = me(testUsers.consented());
		healthy = me(testUsers.consented());
		jdbc.update("delete from insight_recompute_requests");
		doThrow(new IllegalStateException("계산 실패")).when(users).zoneOf(failing);
	}

	@Test
	@DisplayName("앞선 사용자의 계산이 실패해도 뒤 사용자는 계산되고, 실패한 요청은 남아 30초 · 60초 … 뒤로 밀린다")
	void failureDoesNotBlockOthers() {
		var start = clock.instant();
		requests.request(failing, start);
		requests.request(healthy, start.plusSeconds(1));
		clock.advance(Duration.ofSeconds(31));

		assertThat(recompute.runDue()).isEqualTo(1);
		assertThat(requestedAt(healthy)).isNull();
		var now = clock.instant();
		// 첫 실패: 30초 뒤 다시 (묶는 시간 30초를 빼서 저장)
		assertThat(requestedAt(failing)).isEqualTo(now);
		assertThat(failures(failing)).isEqualTo(1);

		// 같은 주기 안에서는 다시 집지 않는다
		assertThat(recompute.runDue()).isZero();

		clock.advance(Duration.ofSeconds(30));
		assertThat(recompute.runDue()).isZero();
		// 두 번째 실패: 60초 뒤
		assertThat(requestedAt(failing)).isEqualTo(clock.instant().plusSeconds(30));
		assertThat(failures(failing)).isEqualTo(2);
	}

	Instant requestedAt(long userId) {
		return jdbc
			.query("select requested_at from insight_recompute_requests where user_id = ?",
					(rs, row) -> rs.getTimestamp(1).toInstant(), userId)
			.stream()
			.findFirst()
			.orElse(null);
	}

	int failures(long userId) {
		return jdbc.queryForObject("select failures from insight_recompute_requests where user_id = ?", Integer.class,
				userId);
	}

	long me(String access) throws Exception {
		var body = mockMvc.perform(get("/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

}
