package com.glucomate.record.application;

import com.glucomate.common.error.GlucomateException;
import com.glucomate.record.RecordErrorCode;
import com.glucomate.user.UserService;

/**
 * 건강정보를 새로 받는 요청(기록 생성 · 수정)의 민감정보 동의 확인. 조회 · 삭제는 확인하지 않는다 (열람 · 삭제는
 * 정보주체 권리).
 */
final class HealthConsent {

	private HealthConsent() {
	}

	static void require(UserService userService, long userId) {
		if (!userService.isHealthConsentActive(userId)) {
			throw new GlucomateException(RecordErrorCode.HEALTH_CONSENT_REVOKED);
		}
	}

}
