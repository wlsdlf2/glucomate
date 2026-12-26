package com.glucomate.auth.social;

import java.util.Optional;

import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.glucomate.auth.domain.SocialProvider;

/**
 * 개발 · 테스트용 검증. "fake-{소셜 사용자 ID}"는 그대로 통과시키고, 그 밖의 토큰은 실제 검증({@link ProviderSocialTokenVerifier})에 넘긴다.
 * 운영에 섞이지 않도록 local · dev · test 프로필에서만 등록한다.
 */
@Component
@Primary
@Profile({ "local", "dev", "test" })
class FakeSocialTokenVerifier implements SocialTokenVerifier {

	static final String PREFIX = "fake-";

	private final ProviderSocialTokenVerifier real;

	FakeSocialTokenVerifier(ProviderSocialTokenVerifier real) {
		this.real = real;
	}

	@Override
	public Optional<String> verify(SocialProvider provider, String socialToken, String rawNonce) {
		if (!socialToken.startsWith(PREFIX)) {
			return real.verify(provider, socialToken, rawNonce);
		}
		return Optional.of(socialToken.substring(PREFIX.length())).filter(id -> !id.isEmpty());
	}

}
