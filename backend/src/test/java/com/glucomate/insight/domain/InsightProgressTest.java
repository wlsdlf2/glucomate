package com.glucomate.insight.domain;

import static com.glucomate.insight.domain.Samples.concat;
import static com.glucomate.insight.domain.Samples.data;
import static com.glucomate.insight.domain.Samples.paired;
import static com.glucomate.insight.domain.Samples.times;
import static com.glucomate.insight.domain.Samples.withMenu;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("인사이트 진행도 (아직 없는 유형이 열리기까지 남은 기록 수)")
class InsightProgressTest {

	final InsightEngine engine = new InsightEngine(InsightSettings.defaults());

	InsightProgress progressOf(InsightData data, InsightType type) {
		return engine.calculate(data).progress().stream().filter(p -> p.type() == type).findFirst().orElseThrow();
	}

	@Test
	@DisplayName("기록이 없으면 유형마다 최소 조건만큼 남는다")
	void empty() {
		var outcome = engine.calculate(data(List.of()));

		assertThat(outcome.results()).isEmpty();
		assertThat(outcome.progress()).extracting(InsightProgress::type, InsightProgress::remaining)
			.containsExactly(org.assertj.core.groups.Tuple.tuple(InsightType.I01, 10),
					org.assertj.core.groups.Tuple.tuple(InsightType.I02, 10),
					org.assertj.core.groups.Tuple.tuple(InsightType.I03, 8),
					org.assertj.core.groups.Tuple.tuple(InsightType.I04, 3),
					org.assertj.core.groups.Tuple.tuple(InsightType.I05, 20),
					org.assertj.core.groups.Tuple.tuple(InsightType.I06, 8),
					org.assertj.core.groups.Tuple.tuple(InsightType.I07, 8));
	}

	@Test
	@DisplayName("끼니별은 가장 가까운 두 끼니의 모자란 수를 더한다")
	void mealTypes() {
		var meals = concat(times(4, () -> paired(MealKind.BREAKFAST, 30)), times(2, () -> paired(MealKind.LUNCH, 30)),
				times(1, () -> paired(MealKind.DINNER, 30)));

		assertThat(progressOf(data(meals), InsightType.I02).remaining()).isEqualTo(4);
	}

	@Test
	@DisplayName("메뉴는 가장 많이 먹은 메뉴와 횟수를 알려 준다")
	void menu() {
		var meals = concat(times(2, () -> withMenu(1, "제육덮밥", 70)), times(1, () -> withMenu(2, "샐러드", 15)));

		var progress = progressOf(data(meals), InsightType.I04);

		assertThat(progress.remaining()).isEqualTo(1);
		assertThat(progress.menuName()).isEqualTo("제육덮밥");
		assertThat(progress.menuCount()).isEqualTo(2);
	}

	@Test
	@DisplayName("이미 있는 유형은 진행도에 없다")
	void unlocked() {
		var meals = concat(times(5, () -> paired(MealKind.BREAKFAST, 30)), times(5, () -> paired(MealKind.LUNCH, 40)));

		assertThat(engine.calculate(data(meals)).progress()).extracting(InsightProgress::type)
			.doesNotContain(InsightType.I02);
	}

}
