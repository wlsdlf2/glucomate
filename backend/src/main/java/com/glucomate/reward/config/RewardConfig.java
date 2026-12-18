package com.glucomate.reward.config;

import java.time.Duration;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.glucomate.reward.domain.RewardPolicy;
import com.glucomate.reward.domain.RewardSettings;
import com.glucomate.reward.domain.WeeklyGoal;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(RewardProperties.class)
class RewardConfig {

	@Bean
	RewardSettings rewardSettings(RewardProperties p) {
		return new RewardSettings(p.fastingRecorded(), p.mealRecorded(), p.pairCompleted(), p.medicationChecked(),
				p.exerciseRecorded(), p.missionDay(), p.missionResult(), p.weeklyGoal(), p.welcome(), p.dailyCap(),
				Duration.ofHours(p.backfillCutoffHours()), Duration.ofDays(p.clockSkewLimitDays()),
				p.weeklyGoalDays());
	}

	@Bean
	RewardPolicy rewardPolicy(RewardSettings settings) {
		return new RewardPolicy(settings);
	}

	@Bean
	WeeklyGoal weeklyGoal(RewardSettings settings) {
		return new WeeklyGoal(settings);
	}

}
