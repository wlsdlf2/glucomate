package com.glucomate.user.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestClock;
import com.jayway.jsonpath.JsonPath;

/**
 * 필수: 만 14세 이상 확인(AGE_14_OR_OLDER) · 약관(TERMS) · 개인정보(PRIVACY) · 민감정보(SENSITIVE_HEALTH). 선택: 마케팅(MARKETING).
 */
@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("동의와 내 정보")
class ConsentIntegrationTest {

	static final String AGE = item("AGE_14_OR_OLDER", true);

	static final String TERMS = item("TERMS", true);

	static final String PRIVACY = item("PRIVACY", true);

	static final String HEALTH = item("SENSITIVE_HEALTH", true);

	static final String MARKETING = item("MARKETING", true);

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	JwtDecoder jwtDecoder;

	@Autowired
	TestClock clock;

	@Test
	@DisplayName("완료 기준 시나리오: 처음 로그인 → 필수 동의 → 내 정보 조회")
	void loginConsentThenMe() throws Exception {
		var login = mockMvc.perform(post("/auth/kakao/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"socialToken\": \"fake-" + UUID.randomUUID() + "\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.newUser").value(true))
				.andReturn().getResponse().getContentAsString();
		String access = JsonPath.read(login, "$.accessToken");

		getMe(access)
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("CONSENT_REQUIRED"));

		postConsents(access, AGE, TERMS, PRIVACY, HEALTH)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.requiredCompleted").value(true));

		getMe(access)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(Long.parseLong(jwtDecoder.decode(access).getSubject())));
	}

	@Nested
	@DisplayName("동의 저장")
	class Save {

		@Test
		@DisplayName("필수 동의를 모두 보내면 저장되고 requiredCompleted=true다 (마케팅은 없어도 된다)")
		void savesRequired() throws Exception {
			var access = newUser();

			postConsents(access, AGE, TERMS, PRIVACY, HEALTH)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.requiredCompleted").value(true))
					.andExpect(jsonPath("$.consents[?(@.type == 'TERMS')].agreed").value(true));
		}

		@Test
		@DisplayName("만 14세 이상 확인이 빠지면 400 VALIDATION_FAILED이고 아무것도 저장되지 않는다")
		void ageConfirmationRequired() throws Exception {
			var access = newUser();

			postConsents(access, TERMS, PRIVACY, HEALTH, MARKETING)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

			assertThat(consentRowCount(access)).isZero();
		}

		@Test
		@DisplayName("필수 항목을 동의하지 않음으로 보내면 400 VALIDATION_FAILED이고 아무것도 저장되지 않는다")
		void requiredMustBeAgreed() throws Exception {
			var access = newUser();

			postConsents(access, AGE, TERMS, PRIVACY, item("SENSITIVE_HEALTH", false))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

			assertThat(consentRowCount(access)).isZero();
		}

		@Test
		@DisplayName("알 수 없는 동의 종류면 400 VALIDATION_FAILED")
		void unknownType() throws Exception {
			postConsents(newUser(), AGE, TERMS, PRIVACY, HEALTH, item("NEWSLETTER", true))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
		}

		@Test
		@DisplayName("철회하면 기존 행을 바꾸지 않고 새 행을 추가한다")
		void revocationAppendsRow() throws Exception {
			var access = newUser();
			postConsents(access, AGE, TERMS, PRIVACY, HEALTH, MARKETING);
			// Access 토큰(30분)이 만료되지 않는 범위에서 시각을 옮긴다
			clock.advance(Duration.ofMinutes(10));

			postConsents(access, item("MARKETING", false)).andExpect(status().isOk());

			var rows = jdbcTemplate.queryForList(
					"select agreed, agreed_at, revoked_at from consents where user_id = ? and type = 'MARKETING' order by id",
					userIdOf(access));
			assertThat(rows).hasSize(2);
			assertThat(rows.get(0).get("agreed")).isEqualTo(true);
			assertThat(rows.get(0).get("revoked_at")).isNull();
			assertThat(rows.get(1).get("agreed")).isEqualTo(false);
			assertThat(rows.get(1).get("revoked_at")).isNotNull();
		}

		@Test
		@DisplayName("동의 현황은 종류별 최신 상태를 보여준다")
		void statusShowsLatest() throws Exception {
			var access = newUser();
			postConsents(access, AGE, TERMS, PRIVACY, HEALTH, MARKETING);
			postConsents(access, item("MARKETING", false));

			getConsents(access)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.consents[?(@.type == 'MARKETING')].agreed").value(false))
					.andExpect(jsonPath("$.consents[?(@.type == 'TERMS')].agreed").value(true));
		}

		@ParameterizedTest(quoteTextArguments = false, name = "{0} 항목은 철회할 수 없다 (400 VALIDATION_FAILED, 그만 쓰려면 탈퇴)")
		@ValueSource(strings = { "AGE_14_OR_OLDER", "TERMS", "PRIVACY" })
		void cannotRevoke(String type) throws Exception {
			var access = newUser();
			postConsents(access, AGE, TERMS, PRIVACY, HEALTH);

			postConsents(access, item(type, false))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
		}

	}

	@Nested
	@DisplayName("필수 동의 확인")
	class Required {

		@Test
		@DisplayName("필수 동의 없이 내 정보를 조회하면 403 CONSENT_REQUIRED")
		void meRequiresConsent() throws Exception {
			getMe(newUser())
					.andExpect(status().isForbidden())
					.andExpect(jsonPath("$.code").value("CONSENT_REQUIRED"));
		}

		@Test
		@DisplayName("필수 동의 전에도 동의 현황은 조회할 수 있다")
		void consentStatusBeforeConsent() throws Exception {
			getConsents(newUser())
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.requiredCompleted").value(false));
		}

		@Test
		@DisplayName("민감정보 동의를 철회해도 CONSENT_REQUIRED는 아니다 (기록 API에서 HEALTH_CONSENT_REVOKED로 따로 막는다)")
		void healthRevocationIsNotConsentRequired() throws Exception {
			var access = newUser();
			postConsents(access, AGE, TERMS, PRIVACY, HEALTH);

			postConsents(access, item("SENSITIVE_HEALTH", false)).andExpect(status().isOk());

			getMe(access).andExpect(status().isOk());
		}

	}

	@Nested
	@DisplayName("약관이 바뀌면")
	class Renewed {

		@Test
		@DisplayName("다시 동의하기 전까지 403 CONSENT_REQUIRED이고, 현황에 다시 동의할 항목만 나온다")
		void requiredAgain() throws Exception {
			var access = oldTerms();

			getMe(access).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CONSENT_REQUIRED"));
			getConsents(access).andExpect(jsonPath("$.requiredCompleted").value(false))
					.andExpect(jsonPath("$.pending.length()").value(1))
					.andExpect(jsonPath("$.pending[0]").value("TERMS"));
		}

		@Test
		@DisplayName("바뀐 항목만 동의하면 다시 쓸 수 있다")
		void agreeAgain() throws Exception {
			var access = oldTerms();

			postConsents(access, TERMS).andExpect(status().isOk())
					.andExpect(jsonPath("$.requiredCompleted").value(true))
					.andExpect(jsonPath("$.pending.length()").value(0));
			getMe(access).andExpect(status().isOk());
		}

		@Test
		@DisplayName("옛 버전으로 동의하면 400이고 저장되지 않는다")
		void oldVersion() throws Exception {
			var access = oldTerms();
			long before = consentRowCount(access);

			postConsents(access, TERMS.replace("2026-12-01", "2026-11-30")).andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
			assertThat(consentRowCount(access)).isEqualTo(before);
		}

		/** 옛 약관에 동의한 사용자 */
		String oldTerms() throws Exception {
			var access = newUser();
			postConsents(access, AGE, TERMS, PRIVACY, HEALTH);
			jdbcTemplate.update("update consents set version = '2026-11-30' where user_id = ? and type = 'TERMS'",
					userIdOf(access));
			return access;
		}

	}

	@Test
	@DisplayName("건강정보 동의를 철회했다가 다시 동의하면 기록할 수 있다")
	void healthAgain() throws Exception {
		var access = newUser();
		postConsents(access, AGE, TERMS, PRIVACY, HEALTH);
		postConsents(access, item("SENSITIVE_HEALTH", false)).andExpect(status().isOk());
		postGlucose(access).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("HEALTH_CONSENT_REVOKED"));

		postConsents(access, HEALTH).andExpect(status().isOk());

		postGlucose(access).andExpect(status().isCreated());
	}

	private ResultActions postGlucose(String access) throws Exception {
		return mockMvc.perform(post("/glucose-records").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"clientRequestId\": \"" + UUID.randomUUID()
						+ "\", \"valueMgDl\": 100, \"measuredAt\": \"2026-12-15T21:00:00Z\", \"context\": \"FASTING\"}"));
	}

	private static String item(String type, boolean agreed) {
		return "{\"type\": \"" + type + "\", \"version\": \"2026-12-01\", \"agreed\": " + agreed + "}";
	}

	private String newUser() throws Exception {
		var body = mockMvc.perform(post("/auth/kakao/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"socialToken\": \"fake-" + UUID.randomUUID() + "\"}"))
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	private ResultActions postConsents(String access, String... items) throws Exception {
		return mockMvc.perform(post("/users/me/consents").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"consents\": [" + String.join(", ", items) + "]}"));
	}

	private ResultActions getConsents(String access) throws Exception {
		return mockMvc.perform(get("/users/me/consents").header(HttpHeaders.AUTHORIZATION, "Bearer " + access));
	}

	private ResultActions getMe(String access) throws Exception {
		return mockMvc.perform(get("/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + access));
	}

	private long userIdOf(String access) {
		return Long.parseLong(jwtDecoder.decode(access).getSubject());
	}

	private long consentRowCount(String access) {
		return jdbcTemplate.queryForObject("select count(*) from consents where user_id = ?", Long.class,
				userIdOf(access));
	}

}
