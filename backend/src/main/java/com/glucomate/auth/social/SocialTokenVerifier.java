package com.glucomate.auth.social;

import java.util.Optional;

import com.glucomate.auth.domain.SocialProvider;

/**
 * 앱이 받은 소셜 토큰을 검증해 소셜 사용자 ID를 돌려준다. 검증에 실패하면 빈 값.
 * 실제 구현(카카오 · 애플 · 구글)은 Phase 2. 그 전에는 운영(prod) 프로필에 구현이 없어 앱이 시작하지 않는다.
 */
public interface SocialTokenVerifier {

	Optional<String> verify(SocialProvider provider, String socialToken);

}
