package com.glucomate.record.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.glucomate.record.domain.pairing.MealGlucosePairing;
import com.glucomate.record.domain.pairing.PairingPolicy;
import com.glucomate.support.IntegrationTest;

@IntegrationTest
@DisplayName("페어링 설정은")
class PairingPropertiesTest {

	@Autowired
	PairingProperties properties;

	@Autowired
	MealGlucosePairing pairing;

	@Test
	@DisplayName("application.yml의 glucomate.pairing 값이 설정값 표와 같다")
	void bindsConfigTableValues() {
		assertThat(properties.toPolicy()).isEqualTo(new PairingPolicy(
				Duration.ofMinutes(30),
				Duration.ofMinutes(90),
				Duration.ofMinutes(150),
				Duration.ofMinutes(120),
				true));
	}

	@Test
	@DisplayName("페어링 규칙이 빈으로 등록된다")
	void registersPairingBean() {
		assertThat(pairing).isNotNull();
	}
}
