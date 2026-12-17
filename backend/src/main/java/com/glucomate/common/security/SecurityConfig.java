package com.glucomate.common.security;

import static org.springframework.security.config.Customizer.withDefaults;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * 공개 경로를 빼고 모든 API에 Access 토큰을 요구한다.
 * 토큰은 헤더로만 받고 세션 · 쿠키를 쓰지 않으므로 CSRF 검사는 끈다.
 */
@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

	/** 토큰을 발급받는 경로. Access가 만료된 뒤에 부르므로, 붙어 온 토큰은 검사하지 않는다 */
	private static final RequestMatcher TOKEN_ENDPOINTS = new OrRequestMatcher(
			PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/auth/{provider}/login"),
			PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/auth/refresh"));

	/** 노출 여부는 springdoc 설정(local · dev만)이 정한다 */
	private static final String[] PUBLIC_PATHS = { "/actuator/health", "/v3/api-docs/**", "/swagger-ui/**",
			"/swagger-ui.html", "/error" };

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http,
			@Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) throws Exception {
		var entryPoint = new ErrorResponseAuthenticationEntryPoint(resolver);
		http.csrf(AbstractHttpConfigurer::disable)
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(requests -> requests
						.requestMatchers(TOKEN_ENDPOINTS).permitAll()
						.requestMatchers(PUBLIC_PATHS).permitAll()
						.anyRequest().authenticated())
				.oauth2ResourceServer(resourceServer -> resourceServer
						.jwt(withDefaults())
						.bearerTokenResolver(bearerTokenResolver())
						.authenticationEntryPoint(entryPoint))
				.exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(entryPoint));
		return http.build();
	}

	private static BearerTokenResolver bearerTokenResolver() {
		var delegate = new DefaultBearerTokenResolver();
		return request -> TOKEN_ENDPOINTS.matches(request) ? null : delegate.resolve(request);
	}

}
