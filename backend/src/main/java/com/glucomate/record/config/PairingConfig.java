package com.glucomate.record.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.glucomate.record.domain.pairing.MealGlucosePairing;

/**
 * 순수 도메인 규칙인 MealGlucosePairing에 설정값을 넣어 빈으로 등록한다.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PairingProperties.class)
class PairingConfig {

	@Bean
	MealGlucosePairing mealGlucosePairing(PairingProperties properties) {
		return new MealGlucosePairing(properties.toPolicy());
	}

}
