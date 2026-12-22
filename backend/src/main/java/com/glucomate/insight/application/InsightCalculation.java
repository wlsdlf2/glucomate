package com.glucomate.insight.application;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.insight.domain.CarbsLevel;
import com.glucomate.insight.domain.FastingSample;
import com.glucomate.insight.domain.GlucoseSample;
import com.glucomate.insight.domain.InsightData;
import com.glucomate.insight.domain.InsightEngine;
import com.glucomate.insight.domain.InsightOutcome;
import com.glucomate.insight.domain.InsightSettings;
import com.glucomate.insight.domain.MealKind;
import com.glucomate.insight.domain.MealSample;
import com.glucomate.insight.domain.ReadingContext;
import com.glucomate.record.RecordReadService;
import com.glucomate.record.RecordReadService.InsightInput;
import com.glucomate.user.UserService;

/** 한 사용자의 지금 기록을 record · user 공개 서비스로 읽어 순수 도메인(InsightEngine)으로 계산한다 */
@Component
class InsightCalculation {

	private final RecordReadService records;

	private final UserService users;

	private final InsightEngine engine;

	private final InsightSettings settings;

	private final TargetRangeReader targets;

	InsightCalculation(RecordReadService records, UserService users, InsightEngine engine, InsightSettings settings,
			TargetRangeReader targets) {
		this.records = records;
		this.users = users;
		this.engine = engine;
		this.settings = settings;
		this.targets = targets;
	}

	@Transactional(readOnly = true)
	InsightOutcome outcomeFor(long userId, Instant now) {
		var zone = users.zoneOf(userId);
		var today = now.atZone(zone).toLocalDate();
		var window = settings.windowFor(today, zone);
		var input = records.insightInput(userId, window.from(), window.to());
		return engine.calculate(dataOf(input, userId, zone, today));
	}

	private InsightData dataOf(InsightInput input, long userId, ZoneId zone, LocalDate today) {
		var pairs = input.pairs().stream().collect(Collectors.toMap(InsightInput.Pair::mealId, Function.identity()));
		var meals = input.meals().stream().map(m -> {
			var pair = pairs.get(m.id());
			return new MealSample(MealKind.valueOf(m.mealType()), m.eatenAt(),
					m.carbsLevel() == null ? null : CarbsLevel.valueOf(m.carbsLevel()), m.carbsG(), m.favoriteMenuId(),
					m.favoriteMenuName(), pair == null ? null : pair.riseMgDl(),
					pair == null ? null : pair.afterMgDl(), pair != null && pair.exerciseAfterMeal());
		}).toList();
		var readings = input.readings()
			.stream()
			.map(r -> new GlucoseSample(r.measuredAt(), r.valueMgDl(), ReadingContext.valueOf(r.context())))
			.toList();
		var fasting = input.fastingDays().stream().map(d -> new FastingSample(d.date(), d.valueMgDl())).toList();
		return new InsightData(meals, readings, fasting, targets.of(userId), zone, today);
	}

}
