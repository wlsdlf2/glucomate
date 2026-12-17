package com.glucomate.common.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * 공개 경로를 빼고 모든 API에 Access 토큰을 요구한다.
 */
@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		// 뼈대: 아직 모든 요청을 허용한다
		http.authorizeHttpRequests(requests -> requests.anyRequest().permitAll());
		return http.build();
	}

}
