package com.glucomate.mission.config;

import java.time.Duration;
import java.util.Optional;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.glucomate.common.error.ErrorCodes;
import com.glucomate.mission.MissionErrorCode;
import com.glucomate.mission.application.MissionTitles;
import com.glucomate.mission.application.SpringAiTextModel;
import com.glucomate.mission.application.TextModel;
import com.glucomate.mission.domain.PolishedTitleRule;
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

	/** AI가 꺼져 있거나 모델 빈이 없으면(spring.ai.model.chat=none) 템플릿 문구만 */
	@Bean
	MissionTitles missionTitles(MissionCopy copy, ObjectProvider<ChatModel> chatModel,
			@Value("${glucomate.ai.enabled}") boolean enabled, @Value("${glucomate.ai.timeout}") Duration timeout,
			@Value("${glucomate.ai.title-max-length}") int maxLength) {
		Optional<TextModel> model = Optional.ofNullable(chatModel.getIfAvailable()).map(SpringAiTextModel::new);
		return new MissionTitles(copy, new PolishedTitleRule(maxLength), model, enabled, timeout);
	}

	@Bean
	MissionCopy missionCopy(MissionSettings settings) {
		return new MissionCopy(settings);
	}

}
