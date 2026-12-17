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
		var body = mockMvc.perform(post("/auth/kakao/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"socialToken\": \"fake-" + UUID.randomUUID() + "\"}"))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	/** 필수 동의 4개(만 14세 이상 확인 · 약관 · 개인정보 · 민감정보)를 마친 새 사용자 */
	public String consented() throws Exception {
		var access = loggedIn();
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

}
