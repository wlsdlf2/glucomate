package com.glucomate.record.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

import com.glucomate.record.domain.pairing.PairingPolicy;

/**
 * glucomate.pairing.* 설정 키. 키 이름과 값은 설정값 표(docs/notion/15) 1절을 따른다.
 */
@ConfigurationProperties("glucomate.pairing")
public record PairingProperties(
		int beforeWindowMinutes,
		int afterMinMinutes,
		int afterMaxMinutes,
		int afterTargetMinutes,
		boolean breakfastUseFasting) {

	public PairingPolicy toPolicy() {
		return new PairingPolicy(
				Duration.ofMinutes(beforeWindowMinutes),
				Duration.ofMinutes(afterMinMinutes),
				Duration.ofMinutes(afterMaxMinutes),
				Duration.ofMinutes(afterTargetMinutes),
				breakfastUseFasting);
	}
}
