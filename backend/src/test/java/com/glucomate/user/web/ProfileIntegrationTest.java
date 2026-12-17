package com.glucomate.user.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.ZoneId;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.glucomate.support.IntegrationTest;
import com.glucomate.user.UserService;
import com.jayway.jsonpath.JsonPath;

@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("프로필")
class ProfileIntegrationTest {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JwtDecoder jwtDecoder;

	@Autowired
	UserService userService;

	@Test
	@DisplayName("새 사용자는 기본 프로필을 가진다 (Asia/Seoul, 공복 80~130, 식후 ~180, 알림 120분)")
	void defaultProfile() throws Exception {
		getMe(consentedUser())
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.profile.timezone").value("Asia/Seoul"))
				.andExpect(jsonPath("$.profile.fastingTarget.min").value(80))
				.andExpect(jsonPath("$.profile.fastingTarget.max").value(130))
				.andExpect(jsonPath("$.profile.postMealTarget.min").value(nullValue()))
				.andExpect(jsonPath("$.profile.postMealTarget.max").value(180))
				.andExpect(jsonPath("$.profile.postMealAlarmMinutes").value(120));
	}

	@Nested
	@DisplayName("수정")
	class Update {

		@Test
		@DisplayName("보낸 항목만 바뀌고 나머지는 그대로다")
		void updatesOnlySentFields() throws Exception {
			var access = consentedUser();

			patchProfile(access, "{\"timezone\": \"America/New_York\", \"postMealAlarmMinutes\": 150}")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.profile.timezone").value("America/New_York"));

			getMe(access)
					.andExpect(jsonPath("$.profile.timezone").value("America/New_York"))
					.andExpect(jsonPath("$.profile.postMealAlarmMinutes").value(150))
					.andExpect(jsonPath("$.profile.fastingTarget.min").value(80))
					.andExpect(jsonPath("$.profile.postMealTarget.max").value(180));
		}

		@Test
		@DisplayName("식후 목표 최소를 정했다가 다시 비울 수 있다")
		void clearsPostMealMin() throws Exception {
			var access = consentedUser();
			patchProfile(access, "{\"postMealTarget\": {\"min\": 100, \"max\": 180}}").andExpect(status().isOk());

			patchProfile(access, "{\"postMealTarget\": {\"min\": null, \"max\": 200}}").andExpect(status().isOk());

			getMe(access)
					.andExpect(jsonPath("$.profile.postMealTarget.min").value(nullValue()))
					.andExpect(jsonPath("$.profile.postMealTarget.max").value(200));
		}

		@Test
		@DisplayName("잘못된 항목이 하나라도 있으면 400 VALIDATION_FAILED이고 아무것도 바뀌지 않는다")
		void rejectsWholeChange() throws Exception {
			var access = consentedUser();

			patchProfile(access, "{\"timezone\": \"America/New_York\", \"postMealAlarmMinutes\": 151}")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

			getMe(access)
					.andExpect(jsonPath("$.profile.timezone").value("Asia/Seoul"))
					.andExpect(jsonPath("$.profile.postMealAlarmMinutes").value(120));
		}

		@Test
		@DisplayName("400 응답의 errors에 틀린 항목을 담는다")
		void reportsFields() throws Exception {
			patchProfile(consentedUser(), "{\"timezone\": \"GMT+9\", \"postMealAlarmMinutes\": 151}")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.errors[*].field")
							.value(containsInAnyOrder("timezone", "postMealAlarmMinutes")))
					.andExpect(jsonPath("$.errors[0].code").value("VALIDATION_FAILED"));
		}

		@Test
		@DisplayName("필수 동의 없이 수정하면 403 CONSENT_REQUIRED")
		void requiresConsent() throws Exception {
			patchProfile(loggedInUser(), "{\"postMealAlarmMinutes\": 150}")
					.andExpect(status().isForbidden())
					.andExpect(jsonPath("$.code").value("CONSENT_REQUIRED"));
		}

	}

	@Nested
	@DisplayName("다른 모듈이 쓰는 공개 서비스")
	class PublicService {

		@Test
		@DisplayName("사용자의 타임존과 식후 알림 시간을 돌려준다")
		void zoneAndAlarm() throws Exception {
			var access = consentedUser();
			patchProfile(access, "{\"timezone\": \"America/New_York\", \"postMealAlarmMinutes\": 90}");
			var userId = userIdOf(access);

			assertThat(userService.zoneOf(userId)).isEqualTo(ZoneId.of("America/New_York"));
			assertThat(userService.postMealAlarmMinutesOf(userId)).isEqualTo(90);
		}

		@Test
		@DisplayName("프로필을 고치지 않은 새 사용자도 기본값을 돌려준다")
		void defaultsForNewUser() throws Exception {
			var userId = userIdOf(loggedInUser());

			assertThat(userService.zoneOf(userId)).isEqualTo(ZoneId.of("Asia/Seoul"));
			assertThat(userService.postMealAlarmMinutesOf(userId)).isEqualTo(120);
		}

	}

	private String loggedInUser() throws Exception {
		var body = mockMvc.perform(post("/auth/kakao/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"socialToken\": \"fake-" + UUID.randomUUID() + "\"}"))
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	private String consentedUser() throws Exception {
		var access = loggedInUser();
		var consents = String.join(", ", item("AGE_14_OR_OLDER"), item("TERMS"), item("PRIVACY"),
				item("SENSITIVE_HEALTH"));
		mockMvc.perform(post("/users/me/consents").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"consents\": [" + consents + "]}"))
				.andExpect(status().isOk());
		return access;
	}

	private static String item(String type) {
		return "{\"type\": \"" + type + "\", \"version\": \"2026-12\", \"agreed\": true}";
	}

	private ResultActions getMe(String access) throws Exception {
		return mockMvc.perform(get("/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + access));
	}

	private ResultActions patchProfile(String access, String body) throws Exception {
		return mockMvc.perform(patch("/users/me/profile").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body));
	}

	private long userIdOf(String access) {
		return Long.parseLong(jwtDecoder.decode(access).getSubject());
	}

}
