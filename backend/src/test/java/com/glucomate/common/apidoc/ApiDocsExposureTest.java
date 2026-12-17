package com.glucomate.common.apidoc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.glucomate.support.IntegrationTest;

@DisplayName("API 문서")
class ApiDocsExposureTest {

	@Nested
	@IntegrationTest
	@AutoConfigureMockMvc
	@DisplayName("기본 설정 (prod와 같음)")
	class DefaultProfile {

		@Autowired
		MockMvc mockMvc;

		@Test
		@DisplayName("/v3/api-docs가 열리지 않는다")
		void apiDocsClosed() throws Exception {
			mockMvc.perform(get("/v3/api-docs"))
					.andExpect(status().isNotFound());
		}

		@Test
		@DisplayName("Swagger UI가 열리지 않는다")
		void swaggerUiClosed() throws Exception {
			mockMvc.perform(get("/swagger-ui/index.html"))
					.andExpect(status().isNotFound());
		}
	}

	@Nested
	@IntegrationTest
	@ActiveProfiles({ "test", "dev" })
	@AutoConfigureMockMvc
	@DisplayName("dev 프로필")
	class DevProfile {

		@Autowired
		MockMvc mockMvc;

		@Test
		@DisplayName("/v3/api-docs가 열린다")
		void apiDocsOpen() throws Exception {
			mockMvc.perform(get("/v3/api-docs"))
					.andExpect(status().isOk());
		}

		@Test
		@DisplayName("API 문서에 앱 이름이 있다")
		void hasAppInfo() throws Exception {
			mockMvc.perform(get("/v3/api-docs"))
					.andExpect(jsonPath("$.info.title").value("글루코메이트 API"));
		}

		@Test
		@DisplayName("API 문서에 공통 에러 응답(ErrorResponse) 스키마가 있다")
		void hasErrorResponseSchema() throws Exception {
			mockMvc.perform(get("/v3/api-docs"))
					.andExpect(jsonPath("$.components.schemas.ErrorResponse.properties.code").exists())
					.andExpect(jsonPath("$.components.schemas.ErrorResponse.properties.traceId").exists())
					.andExpect(jsonPath("$.components.schemas.ErrorResponse.properties.errors").exists());
		}

		@Test
		@DisplayName("API 문서에 Bearer(JWT) 보안 스킴이 있다 (Swagger UI에서 토큰을 넣을 수 있다)")
		void hasBearerScheme() throws Exception {
			mockMvc.perform(get("/v3/api-docs"))
					.andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
					.andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
					.andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"));
		}

		@Test
		@DisplayName("보호된 API는 Bearer 토큰이 필요하다고 표시된다")
		void protectedOperationRequiresBearer() throws Exception {
			mockMvc.perform(get("/v3/api-docs"))
					.andExpect(jsonPath("$.paths['/users/me'].get.security[0].bearerAuth").exists())
					.andExpect(jsonPath("$.paths['/auth/logout'].post.security[0].bearerAuth").exists());
		}

		@Test
		@DisplayName("로그인 · 토큰 갱신은 Bearer 토큰이 필요하다고 표시되지 않는다")
		void tokenEndpointsArePublic() throws Exception {
			mockMvc.perform(get("/v3/api-docs"))
					.andExpect(jsonPath("$.paths['/auth/{provider}/login'].post").exists())
					.andExpect(jsonPath("$.paths['/auth/{provider}/login'].post.security").doesNotExist())
					.andExpect(jsonPath("$.paths['/auth/refresh'].post.security").doesNotExist())
					.andExpect(jsonPath("$.security").doesNotExist());
		}
	}
}
