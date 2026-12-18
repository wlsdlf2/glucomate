package com.glucomate.record.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.glucomate.record.domain.fasting.FastingPolicy;
import com.glucomate.support.IntegrationTest;

@IntegrationTest
@DisplayName("공복 설정은")
class FastingPropertiesTest {

	@Autowired
	FastingProperties properties;

	@Test
	@DisplayName("application.yml의 glucomate.fasting.min-hours-since-meal이 설정값 표와 같다 (8시간)")
	void bindsConfigTableValue() {
		assertThat(properties.toPolicy()).isEqualTo(new FastingPolicy(Duration.ofHours(8)));
	}

	@Test
	@DisplayName("공복 조회 기간 상한은 92일이다 (가정값)")
	void bindsQueryMaxDays() {
		assertThat(properties.queryMaxDays()).isEqualTo(92);
	}

}
