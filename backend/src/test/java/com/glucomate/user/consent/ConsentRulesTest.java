package com.glucomate.user.consent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("필수 동의 규칙")
class ConsentRulesTest {

	final ConsentRules rules = new ConsentRules(Map.of(ConsentType.AGE_14_OR_OLDER, "2026-12-01", ConsentType.TERMS,
			"2026-12-18", ConsentType.PRIVACY, "2026-12-01", ConsentType.SENSITIVE_HEALTH, "2026-12-01"));

	final Map<ConsentType, Consent> latest = new EnumMap<>(ConsentType.class);

	@BeforeEach
	void allAgreed() {
		for (var type : ConsentType.values()) {
			if (type.required()) {
				put(type, "2026-12-18", true);
			}
		}
	}

	@Test
	@DisplayName("동의한 적이 없으면 필수 4개가 모두 남아 있다")
	void none() {
		assertThat(rules.pending(Map.of())).containsExactlyInAnyOrder(ConsentType.AGE_14_OR_OLDER, ConsentType.TERMS,
				ConsentType.PRIVACY, ConsentType.SENSITIVE_HEALTH);
	}

	@ParameterizedTest(name = "약관을 {0} 버전으로 동의했으면 다시 동의가 필요한지: {1}")
	@CsvSource({ "2026-12-17, true", "2026-12-18, false", "2027-01-01, false" })
	void version(String agreed, boolean needed) {
		put(ConsentType.TERMS, agreed, true);

		assertThat(rules.pending(latest).contains(ConsentType.TERMS)).isEqualTo(needed);
		assertThat(rules.pending(latest)).doesNotContain(ConsentType.PRIVACY);
	}

	@Test
	@DisplayName("건강정보 동의를 철회한 사람에게는 다시 동의하라고 막지 않는다 (철회 상태를 지킴)")
	void revokedHealth() {
		put(ConsentType.SENSITIVE_HEALTH, "2026-11-01", false);

		assertThat(rules.pending(latest)).isEmpty();
	}

	@ParameterizedTest(name = "버전 \"{0}\"")
	@ValueSource(strings = { "zzz", "9", "2026-12-9", "2027-02-30", "2027-01-01x" })
	@DisplayName("날짜(yyyy-MM-dd)가 아닌 버전은 지금 버전으로 보지 않는다 (필수가 아닌 항목도)")
	void malformedVersion(String version) {
		assertThat(rules.current(ConsentType.TERMS, version)).isFalse();
		assertThat(rules.current(ConsentType.MARKETING, version)).isFalse();
	}

	@Test
	@DisplayName("설정한 버전이 날짜가 아니면 시작할 때 실패한다")
	void malformedRequiredVersion() {
		assertThatThrownBy(() -> new ConsentRules(Map.of(ConsentType.AGE_14_OR_OLDER, "2026-12-01", ConsentType.TERMS,
				"2026-12", ConsentType.PRIVACY, "2026-12-01", ConsentType.SENSITIVE_HEALTH, "2026-12-01")))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@DisplayName("필수 항목의 지금 버전이 설정에 없으면 시작할 때 실패한다")
	void missingVersion() {
		assertThatThrownBy(() -> new ConsentRules(Map.of(ConsentType.TERMS, "2026-12-18")))
			.isInstanceOf(IllegalArgumentException.class);
	}

	void put(ConsentType type, String version, boolean agreed) {
		latest.put(type, Consent.of(1L, type, version, agreed, Instant.EPOCH));
	}

}
