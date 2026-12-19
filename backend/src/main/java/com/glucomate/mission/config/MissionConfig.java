package com.glucomate.mission.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.glucomate.common.error.ErrorCodes;
import com.glucomate.mission.MissionErrorCode;
import com.glucomate.mission.domain.MissionCopy;
import com.glucomate.mission.domain.MissionJudge;
import com.glucomate.mission.domain.MissionResultJudge;
import com.glucomate.mission.domain.MissionSettings;
import com.glucomate.mission.domain.MissionSuggester;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(MissionProperties.class)
class MissionConfig {

	/**
	 * 저혈당 기준은 안전 안내와 같은 값 (glucomate.safety.low-threshold, 설정값 표 mission.low-excluded), M-04 제목의 식후
	 * 측정 시각은 페어링 목표 시각
	 */
	@Bean
	MissionSettings missionSettings(MissionProperties p, @Value("${glucomate.safety.low-threshold}") int lowThreshold,
			@Value("${glucomate.pairing.after-target-minutes}") int postMealTargetMinutes) {
		return new MissionSettings(p.maxConcurrent(), p.maxSuggestionsPerDay(), p.defaultDays(),
				p.defaultTargetCount(), p.lowFrequencyTargetCount(), p.baselineWindowDays(), p.result().minSamples(),
				p.result().minDiffMgDl(), p.walk().afterMealMinutes(), p.earlyDinnerCutoffHour(), lowThreshold,
				p.walk().suggestedMinutes(), postMealTargetMinutes);
	}

	@Bean
	ErrorCodes missionErrorCodes() {
		return ErrorCodes.of(MissionErrorCode.values());
	}

	@Bean
	MissionSuggester missionSuggester(MissionSettings settings) {
		return new MissionSuggester(settings);
	}

	@Bean
	MissionJudge missionJudge(MissionSettings settings) {
		return new MissionJudge(settings);
	}

	@Bean
	MissionResultJudge missionResultJudge(MissionSettings settings) {
		return new MissionResultJudge(settings);
	}

	@Bean
	MissionCopy missionCopy(MissionSettings settings) {
		return new MissionCopy(settings);
	}

}
