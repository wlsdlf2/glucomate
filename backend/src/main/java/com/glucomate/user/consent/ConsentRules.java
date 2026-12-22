package com.glucomate.user.consent;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** 어떤 필수 항목에 (다시) 동의를 받아야 하는지 */
class ConsentRules {

	private final Map<ConsentType, String> requiredVersions;

	/** @param requiredVersions 항목마다 지금 유효한 가장 이른 버전 (날짜라 문자열 순서가 곧 시간 순서) */
	ConsentRules(Map<ConsentType, String> requiredVersions) {
		this.requiredVersions = Map.copyOf(requiredVersions);
		if (Arrays.stream(ConsentType.values()).anyMatch(t -> t.required() && !this.requiredVersions.containsKey(t))) {
			throw new IllegalArgumentException("필수 동의 버전(glucomate.consent.required-versions)이 빠져 있어요.");
		}
	}

	/**
	 * 동의가 필요한 필수 항목. 철회할 수 있는 항목을 철회한 것은 사용자의 선택이라 다시 요구하지 않는다.
	 * @param latest 종류별 마지막 동의 · 철회
	 */
	Set<ConsentType> pending(Map<ConsentType, Consent> latest) {
		var pending = EnumSet.noneOf(ConsentType.class);
		for (var type : ConsentType.values()) {
			if (type.required() && !settled(type, latest.get(type))) {
				pending.add(type);
			}
		}
		return pending;
	}

	/** 그 버전으로 동의하면 되는지 */
	boolean current(ConsentType type, String version) {
		var required = requiredVersions.get(type);
		return required == null || version.compareTo(required) >= 0;
	}

	private boolean settled(ConsentType type, Consent consent) {
		if (consent == null) {
			return false;
		}
		return consent.isAgreed() ? current(type, consent.getVersion()) : type.revocable();
	}

}
