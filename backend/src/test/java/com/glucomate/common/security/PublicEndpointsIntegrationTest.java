package com.glucomate.common.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import com.glucomate.support.IntegrationTest;

@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("보안 설정 (전체 앱)")
class PublicEndpointsIntegrationTest {

	@Autowired
	MockMvc mockMvc;

	@Test
	@DisplayName("헬스체크는 토큰 없이 200")
	void healthIsPublic() throws Exception {
		mockMvc.perform(get("/actuator/health"))
				.andExpect(status().isOk());
	}

	@Test
	@DisplayName("API 경로를 토큰 없이 요청하면 401 UNAUTHORIZED (전체 앱에도 보안 설정이 적용된다)")
	void apiRequiresToken() throws Exception {
		mockMvc.perform(get("/users/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
	}

}
