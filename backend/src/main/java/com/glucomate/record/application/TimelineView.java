package com.glucomate.record.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.glucomate.record.domain.exercise.ExerciseIntensity;
import com.glucomate.record.domain.exercise.ExerciseKind;
import com.glucomate.record.domain.glucose.GlucoseContext;
import com.glucomate.record.domain.meal.CarbsLevel;
import com.glucomate.record.domain.meal.MealSource;
import com.glucomate.record.domain.meal.MealType;

/**
 * 하루 타임라인 응답 (GET /timeline). items는 시각순이고, 종류는 type(MEAL · EXERCISE · GLUCOSE)으로 구분한다.
 *
 * @param timezone 하루를 나눈 사용자 타임존
 * @param fasting 그날의 공복 값. 없으면 null
 */
public record TimelineView(LocalDate date, String timezone, Fasting fasting, List<Item> items) {

	public record Fasting(long recordId, int valueMgDl, Instant measuredAt) {
	}

	@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "type")
	@JsonSubTypes({ @JsonSubTypes.Type(value = MealItem.class, name = "MEAL"),
			@JsonSubTypes.Type(value = ExerciseItem.class, name = "EXERCISE"),
			@JsonSubTypes.Type(value = GlucoseItem.class, name = "GLUCOSE") })
	public sealed interface Item permits MealItem, ExerciseItem, GlucoseItem {
	}

	/**
	 * @param needsMenu 메뉴가 없어 '메뉴 추가'를 표시할지
	 * @param pair 식사-혈당 짝. 없으면 null
	 */
	/**
	 * @param postMealAlarmAt 예약된 식후 측정 알림 시각. 이미 지났거나 없으면 null
	 */
	public record MealItem(long id, MealType mealType, Instant eatenAt, String menuText, Integer carbsG,
			CarbsLevel carbsLevel, MealSource source, boolean needsMenu, Pair pair, Instant postMealAlarmAt,
			long version) implements Item {
	}

	/**
	 * @param before 식전 값(아침은 그날 공복 값일 수 있음). 없으면 null
	 * @param after 식후 값. 다른 날(자정 넘어) 잰 값일 수 있음
	 * @param riseMgDl 식후 - 식전. 식전 값이 없으면 null
	 */
	public record Pair(Point before, Point after, Integer riseMgDl, boolean exerciseAfterMeal,
			boolean otherMealBetween) {
	}

	public record Point(long id, int valueMgDl, Instant measuredAt) {
	}

	/**
	 * @param afterMeal 운동 시작 전 식후 운동 창(설정값) 안에 먹은 식사가 있는지
	 */
	public record ExerciseItem(long id, ExerciseKind kind, Instant startedAt, int durationMin,
			ExerciseIntensity intensity, boolean afterMeal, long version) implements Item {
	}

	/** @param pairedMealId 이 혈당을 식후 값으로 쓰는 식사 (전날 식사일 수 있음). 없으면 null */
	public record GlucoseItem(long id, int valueMgDl, Instant measuredAt, GlucoseContext context, Long pairedMealId,
			long version) implements Item {
	}

}
