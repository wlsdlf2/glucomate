package com.glucomate.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.glucomate.common.ratelimit.RateLimitRule;
import com.glucomate.common.ratelimit.RateLimited;
import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestUsers;

/** 보안 점검 (docs/security-check.md): 새 API를 만들 때 빠뜨리면 여기서 실패한다 */
@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("모든 API의 접근 제한")
class EndpointSecurityTest {

	/** 토큰 없이 부르는 API */
	private static final Set<String> PUBLIC = Set.of("POST /auth/{provider}/login", "POST /auth/refresh",
			"POST /auth/apple/notifications");

	/** 지난 요청의 토큰을 본문으로 받아 사용자를 정하는 API */
	private static final Set<String> USER_FROM_BODY = Set.of("POST /auth/logout");

	@Autowired
	MockMvc mockMvc;

	@Autowired
	@Qualifier("requestMappingHandlerMapping")
	RequestMappingHandlerMapping mappings;

	record Endpoint(HttpMethod method, String path, HandlerMethod handler) {

		String key() {
			return method + " " + path;
		}

	}

	@Test
	@DisplayName("로그인 · 토큰 갱신을 빼고 모두 토큰이 없으면 401")
	void requiresToken() throws Exception {
		var open = new ArrayList<String>();
		for (var e : endpoints()) {
			int status = mockMvc.perform(request(e.method(), url(e))).andReturn().getResponse().getStatus();
			if (status != 401 && !PUBLIC.contains(e.key())) {
				open.add(e.key() + " → " + status);
			}
		}

		assertThat(open).isEmpty();
	}

	@Test
	@DisplayName("토큰이 필요한 API는 모두 로그인한 사용자(@CurrentUserId)로 자료를 가린다")
	void scopedToCurrentUser() {
		assertThat(endpoints()).filteredOn(e -> !PUBLIC.contains(e.key()) && !USER_FROM_BODY.contains(e.key()))
			.filteredOn(e -> Arrays.stream(e.handler().getMethodParameters())
				.noneMatch(p -> p.hasParameterAnnotation(CurrentUserId.class)))
			.extracting(Endpoint::key)
			.isEmpty();
	}

	@Test
	@DisplayName("사용자별 횟수 제한은 로그인해야 부르는 API에만 붙는다")
	void userRateLimitNeedsLogin() {
		assertThat(endpoints()).filteredOn(e -> {
			var limited = e.handler().getMethodAnnotation(RateLimited.class);
			return limited != null && limited.value() == RateLimitRule.RECORD_WRITE;
		}).isNotEmpty().allMatch(e -> !PUBLIC.contains(e.key()));
	}

	@Test
	@DisplayName("없는(또는 남의) 번호는 조회 · 삭제 · 동작 모두 404이고 403이 아니다")
	void unknownIdIsNotFound() throws Exception {
		var token = new TestUsers(mockMvc).consented();
		var wrong = new ArrayList<String>();
		int checked = 0;
		for (var e : endpoints()) {
			// 본문이 필요한 수정(PATCH) · 알림 응답은 각 기능 테스트에서 본다
			if (!e.path().contains("{id}") || e.method() == HttpMethod.PATCH || e.path().startsWith("/notifications")) {
				continue;
			}
			checked++;
			int status = mockMvc.perform(request(e.method(), url(e)).header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)).andReturn().getResponse().getStatus();
			if (status != 404) {
				wrong.add(e.key() + " → " + status);
			}
		}

		assertThat(wrong).isEmpty();
		assertThat(checked).isPositive();
	}

	private static String url(Endpoint e) {
		return e.path().replace("{id}", "999999999").replace("{provider}", "kakao").replaceAll("\\{\\w+}", "WALL");
	}

	private List<Endpoint> endpoints() {
		var found = new ArrayList<Endpoint>();
		mappings.getHandlerMethods().forEach((RequestMappingInfo info, HandlerMethod handler) -> {
			if (!handler.getBeanType().getName().startsWith("com.glucomate")) {
				return;
			}
			info.getPatternValues()
				.forEach(path -> info.getMethodsCondition()
					.getMethods()
					.forEach(m -> found.add(new Endpoint(m.asHttpMethod(), path, handler))));
		});
		assertThat(found).hasSizeGreaterThan(40);
		return found;
	}

}
