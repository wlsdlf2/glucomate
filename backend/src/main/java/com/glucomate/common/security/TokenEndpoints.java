package com.glucomate.common.security;

import java.util.List;

import org.springframework.http.HttpMethod;

/**
 * Access 토큰 없이 부르는 공개 경로. 보안 설정(토큰 없이 허용)과 API 문서(토큰 필요 표시 제외)가 같은 목록을 쓴다.
 */
public final class TokenEndpoints {

	public record Endpoint(HttpMethod method, String path) {
	}

	public static final List<Endpoint> ALL = List.of(
			new Endpoint(HttpMethod.POST, "/auth/{provider}/login"),
			new Endpoint(HttpMethod.POST, "/auth/refresh"),
			// Apple이 부른다. 본문의 서명으로 확인
			new Endpoint(HttpMethod.POST, "/auth/apple/notifications"));

	private TokenEndpoints() {
	}

	public static boolean contains(HttpMethod method, String path) {
		return ALL.contains(new Endpoint(method, path));
	}

}
