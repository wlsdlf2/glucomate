package com.glucomate.notification.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.glucomate.notification.domain.AlarmPlanner;
import com.glucomate.notification.domain.AlarmSettings;

@Configuration
@EnableConfigurationProperties(AlarmProperties.class)
class AlarmConfig {

	@Bean
	AlarmSettings alarmSettings(AlarmProperties p) {
		return new AlarmSettings(p.mealCheckDelayMinutes(), p.sendWindowMinutes(), p.quietStart(), p.quietEnd(),
				p.dailyCap(), p.medication().beforeMealOffsetMinutes(), p.medication().afterMealOffsetMinutes());
	}

	@Bean
	AlarmPlanner alarmPlanner(AlarmSettings settings) {
		return new AlarmPlanner(settings);
	}

}
