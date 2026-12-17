package com.glucomate.auth.social;

import java.util.Optional;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.glucomate.auth.domain.SocialProvider;

/**
 * 개발 · 테스트용 가짜 검증. "fake-{소셜 사용자 ID}" 형식만 통과시킨다.
 * 운영에 섞이지 않도록 local · dev · test 프로필에서만 등록한다.
 */
@Component
@Profile({ "local", "dev", "test" })
class FakeSocialTokenVerifier implements SocialTokenVerifier {

	static final String PREFIX = "fake-";

	@Override
	public Optional<String> verify(SocialProvider provider, String socialToken) {
		if (socialToken.startsWith(PREFIX) && socialToken.length() > PREFIX.length()) {
			return Optional.of(socialToken.substring(PREFIX.length()));
		}
		return Optional.empty();
	}

}
