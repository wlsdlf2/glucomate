package com.glucomate.user.consent;

/**
 * 동의 종류. required는 서비스 이용에 꼭 필요한 항목, revocable은 철회할 수 있는 항목.
 * 약관 · 개인정보 · 만 14세 이상 확인은 철회 대신 탈퇴로 안내한다.
 */
public enum ConsentType {

	AGE_14_OR_OLDER(true, false),
	TERMS(true, false),
	PRIVACY(true, false),
	SENSITIVE_HEALTH(true, true),
	MARKETING(false, true);

	private final boolean required;

	private final boolean revocable;

	ConsentType(boolean required, boolean revocable) {
		this.required = required;
		this.revocable = revocable;
	}

	public boolean required() {
		return required;
	}

	public boolean revocable() {
		return revocable;
	}

}
