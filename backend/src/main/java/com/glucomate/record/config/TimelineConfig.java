package com.glucomate.record.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.glucomate.record.domain.timeline.TimelineAssembler;

/**
 * 순수 도메인 규칙인 하루 타임라인 조립을 빈으로 등록한다.
 */
@Configuration(proxyBeanMethods = false)
class TimelineConfig {

	@Bean
	TimelineAssembler timelineAssembler() {
		return new TimelineAssembler();
	}

}
