package com.glucomate.medication.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.glucomate.common.error.ErrorCodes;
import com.glucomate.medication.MedicationErrorCode;
import com.glucomate.medication.domain.MedicationRules;
import com.glucomate.medication.domain.MedicationSettings;

@Configuration
@EnableConfigurationProperties(MedicationProperties.class)
class MedicationConfig {

	@Bean
	MedicationRules medicationRules(MedicationProperties p) {
		return new MedicationRules(new MedicationSettings(p.maxSchedules(), p.maxLabels(), p.labelMaxLength()));
	}

	@Bean
	ErrorCodes medicationErrorCodes() {
		return ErrorCodes.of(MedicationErrorCode.values());
	}

}
