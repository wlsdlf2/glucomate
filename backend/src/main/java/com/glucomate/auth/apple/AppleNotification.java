package com.glucomate.auth.apple;

import java.util.Set;

/** Apple 서버 알림의 종류와 Apple 사용자 ID */
public record AppleNotification(String type, String subject) {

	/** 지금 문서는 account-deleted, 이전 문서는 account-delete */
	private static final Set<String> SIGN_OUT = Set.of("consent-revoked", "account-deleted", "account-delete");

	/** Apple 계정 자체가 삭제됐는지. 다시 로그인할 수 없으므로 데이터를 지운다 */
	public boolean deletesAccount() {
		return type.equals("account-deleted") || type.equals("account-delete");
	}

	/** 사용자가 Apple 쪽에서 연결을 끊었는지 (로그아웃시켜야 하는 알림) */
	public boolean endsAuthorization() {
		return SIGN_OUT.contains(type);
	}

}
