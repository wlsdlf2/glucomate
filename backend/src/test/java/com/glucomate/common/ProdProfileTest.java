package com.glucomate.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.glucomate.support.IntegrationTest;

@IntegrationTest
@ActiveProfiles({ "prod", "test" })
@TestPropertySource(properties = "PUSH_PROVIDER=fake")
@AutoConfigureMockMvc
@DisplayName("운영(prod) 프로필")
class ProdProfileTest {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	Environment env;

	@Test
	@DisplayName("API 문서는 닫고 상태 확인은 자세한 내용 없이 연다")
	void exposure() throws Exception {
		mockMvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound());
		mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isNotFound());
		mockMvc.perform(get("/actuator/health")).andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("UP"))
			.andExpect(jsonPath("$.components").doesNotExist());
		mockMvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
	}

	@Test
	@DisplayName("끝난 요청을 기다렸다 내려가고, 접근 로그 · SQL 로그를 켜지 않는다")
	void runtime() {
		assertThat(env.getProperty("server.shutdown")).isEqualTo("graceful");
		assertThat(env.getProperty("server.tomcat.accesslog.enabled", "false")).isEqualTo("false");
		assertThat(env.getProperty("spring.jpa.show-sql", "false")).isEqualTo("false");
	}

}
