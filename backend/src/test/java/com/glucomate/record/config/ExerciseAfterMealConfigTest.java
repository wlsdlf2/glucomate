package com.glucomate.record.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.glucomate.record.domain.pairing.ExerciseAfterMeal;
import com.glucomate.support.IntegrationTest;

@IntegrationTest
@DisplayName("식후 운동 설정은")
class ExerciseAfterMealConfigTest {

	@Autowired
	ExerciseAfterMeal exerciseAfterMeal;

	@Test
	@DisplayName("application.yml의 glucomate.exercise.after-meal-window-minutes가 설정값 표와 같다 (120분)")
	void bindsConfigTableValue() {
		assertThat(exerciseAfterMeal).isEqualTo(new ExerciseAfterMeal(Duration.ofMinutes(120)));
	}

}
