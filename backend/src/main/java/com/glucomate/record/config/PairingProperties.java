package com.glucomate.record.config;

import com.glucomate.record.domain.pairing.PairingPolicy;

/**
 * glucomate.pairing.* 설정 키. 키 이름과 값은 설정값 표(docs/notion/15) 1절을 따른다.
 */
public record PairingProperties(
		int beforeWindowMinutes,
		int afterMinMinutes,
		int afterMaxMinutes,
		int afterTargetMinutes,
		boolean breakfastUseFasting) {

	public PairingPolicy toPolicy() {
		throw new UnsupportedOperationException("아직 구현하지 않음");
	}
}
