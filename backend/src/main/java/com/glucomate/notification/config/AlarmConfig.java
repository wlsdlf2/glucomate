package com.glucomate.notification.config;

import java.time.Duration;
import java.util.Map;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.glucomate.notification.domain.AlarmPlanner;
import com.glucomate.notification.domain.AlarmSettings;
import com.glucomate.notification.domain.FrequencyRules;
import com.glucomate.notification.domain.RecordGap;

@Configuration
@EnableConfigurationProperties(AlarmProperties.class)
class AlarmConfig {

	@Bean
	AlarmSettings alarmSettings(AlarmProperties p) {
		var meals = p.defaultMealTimes();
		return new AlarmSettings(p.mealCheckDelayMinutes(), p.sendWindowMinutes(), p.quietStart(), p.quietEnd(),
				p.dailyCap(), p.medication().beforeMealOffsetMinutes(), p.medication().afterMealOffsetMinutes(),
				p.missionBeforeMealMinutes(), p.fewMeasureDays(),
				Map.of("BREAKFAST", meals.breakfast(), "LUNCH", meals.lunch(), "DINNER", meals.dinner()));
	}

	@Bean
	FrequencyRules frequencyRules(AlarmProperties p) {
		return new FrequencyRules(p.ignoreStreak(), Duration.ofHours(p.ignoreAfterHours()),
				p.reduced().halfEveryDays(), p.reduced().weeklyEveryDays());
	}

	@Bean
	RecordGap recordGap(AlarmProperties p) {
		var stages = p.reengage();
		return new RecordGap(stages.dailyFrom(), stages.weeklyFrom(), stages.pauseFrom(), stages.weeklyEveryDays());
	}

	@Bean
	AlarmPlanner alarmPlanner(AlarmSettings settings, RecordGap gap, FrequencyRules rules) {
		return new AlarmPlanner(settings, gap, rules);
	}

}
