package com.glucomate.auth.social;

import java.util.Optional;

import com.glucomate.auth.domain.SocialProvider;

/**
 * 앱이 받은 소셜 토큰을 검증해 소셜 사용자 ID를 돌려준다. 검증에 실패하면 빈 값.
 * 실제 구현은 {@link ProviderSocialTokenVerifier} (카카오 · Google · Apple).
 * {@code rawNonce}는 ID 토큰을 쓰는 Google · Apple만 확인한다.
 */
public interface SocialTokenVerifier {

	Optional<String> verify(SocialProvider provider, String socialToken, String rawNonce);

}
