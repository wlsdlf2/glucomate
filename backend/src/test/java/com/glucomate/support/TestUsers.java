package com.glucomate.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

/**
 * 통합 테스트용 사용자: 가짜 소셜 로그인으로 새 사용자를 만들고 Access 토큰을 돌려준다.
 */
public final class TestUsers {

	private final MockMvc mockMvc;

	public TestUsers(MockMvc mockMvc) {
		this.mockMvc = mockMvc;
	}

	/** 로그인만 한 새 사용자 (필수 동의 전) */
	public String loggedIn() throws Exception {
		return loggedIn("fake-" + UUID.randomUUID());
	}

	/** 그 소셜 계정으로 로그인 (같은 값이면 같은 사용자, 시계를 옮긴 뒤 새 Access 토큰이 필요할 때) */
	public String loggedIn(String socialToken) throws Exception {
		var body = mockMvc.perform(post("/auth/kakao/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"socialToken\": \"" + socialToken + "\"}"))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	/** 필수 동의 4개(만 14세 이상 확인 · 약관 · 개인정보 · 민감정보)를 마친 새 사용자 */
	public String consented() throws Exception {
		return consented("fake-" + UUID.randomUUID());
	}

	/** 그 소셜 계정으로 로그인하고 필수 동의 4개와 온보딩을 마친 사용자 */
	public String consented(String socialToken) throws Exception {
		var access = consentedOnly(socialToken);
		mockMvc.perform(post("/users/me/onboarding").header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
				.andExpect(status().isOk());
		return access;
	}

	/** 필수 동의만 마치고 온보딩(기본 정보 · 생활 시간 · 알림 · 테마)은 아직인 사용자 */
	public String consentedOnly(String socialToken) throws Exception {
		var access = loggedIn(socialToken);
		var consents = String.join(", ", item("AGE_14_OR_OLDER"), item("TERMS"), item("PRIVACY"),
				item("SENSITIVE_HEALTH"));
		mockMvc.perform(post("/users/me/consents").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"consents\": [" + consents + "]}"))
				.andExpect(status().isOk());
		return access;
	}

	private static String item(String type) {
		return "{\"type\": \"" + type + "\", \"version\": \"2026-12-01\", \"agreed\": true}";
	}

}
