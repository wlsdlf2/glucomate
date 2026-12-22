package com.glucomate.mission.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.glucomate.mission.domain.MealKind;
import com.glucomate.mission.domain.MissionCopy;
import com.glucomate.mission.domain.MissionSettings;
import com.glucomate.mission.domain.MissionTarget;
import com.glucomate.mission.domain.MissionTemplate;
import com.glucomate.mission.domain.PolishedTitleRule;

class MissionTitlesTest {

	static final MissionCopy COPY = new MissionCopy(new MissionSettings(2, 3, 7, 3, 2, 30, 3, 10, 60, 20, 70, 15, 120));

	static final MissionTarget MENU = new MissionTarget(MissionTemplate.M03, null, "MENU:7", "짜장면", null);

	static final String TEMPLATE = "짜장면 대신 다른 메뉴를 먹으면 내 혈당은 어떨까?";

	final List<String> sent = new ArrayList<>();

	MissionTitles titles(TextModel model, boolean enabled) {
		return new MissionTitles(COPY, new PolishedTitleRule(60), Optional.ofNullable(model), enabled,
				Duration.ofMillis(300));
	}

	TextModel answering(String answer) {
		return (system, user) -> {
			sent.add(user);
			return answer;
		};
	}

	@Test
	@DisplayName("AI가 꺼져 있거나 모델이 없으면 템플릿 제목")
	void disabled() {
		assertThat(titles(answering("{대상} 말고 다른 걸 먹어 볼까?"), false).title(MENU)).isEqualTo(TEMPLATE);
		assertThat(titles(null, true).title(MENU)).isEqualTo(TEMPLATE);
		assertThat(sent).isEmpty();
	}

	@Test
	@DisplayName("대상 이름은 보내지 않고 {대상}으로 비운 틀만 보내며, 다듬은 문장에 이름을 채운다")
	void polishedAndFilled() {
		var title = titles(answering("\"{대상} 말고 다른 메뉴를 먹어 보면 어떨까?\""), true).title(MENU);

		assertThat(title).isEqualTo("짜장면 말고 다른 메뉴를 먹어 보면 어떨까?");
		assertThat(sent).singleElement().asString().contains("{대상}").doesNotContain("짜장면");
	}

	@Test
	@DisplayName("조건에 맞지 않는 문장 · 예외 · 시간 초과면 템플릿 제목")
	void fallbacks() {
		assertThat(titles(answering("다른 메뉴를 먹어 보면 치료에 좋을까?"), true).title(MENU)).isEqualTo(TEMPLATE);
		assertThat(titles((s, u) -> {
			throw new IllegalStateException("down");
		}, true).title(MENU)).isEqualTo(TEMPLATE);

		long started = System.nanoTime();
		var slow = titles((s, u) -> {
			Thread.sleep(2000);
			return "{대상} 말고 다른 메뉴는 어떨까?";
		}, true).title(MENU);
		assertThat(slow).isEqualTo(TEMPLATE);
		assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofMillis(1500));
	}

	@Test
	@DisplayName("끼니 실험은 끼니 이름도 비운다")
	void mealLabel() {
		var target = new MissionTarget(MissionTemplate.M01, MealKind.DINNER, null, null, null);

		var title = titles(answering("{대상} 탄수화물을 조금 줄여 보면 어떨까?"), true).title(target);

		assertThat(title).isEqualTo("저녁 탄수화물을 조금 줄여 보면 어떨까?");
		assertThat(sent.getFirst()).doesNotContain("저녁");
	}

	@Test
	@DisplayName("대상 자리가 있는 틀에만 {대상}을 남기라는 지시를 보낸다")
	void placeholderInstructionOnlyWhenNeeded() {
		var systems = new ArrayList<String>();
		TextModel model = (system, user) -> {
			systems.add(system);
			return user;
		};
		var habit = new MissionTarget(MissionTemplate.M06, null, null, null, null);

		titles(model, true).title(MENU);
		titles(model, true).title(habit);

		assertThat(systems.get(0)).contains("{대상}");
		assertThat(systems.get(1)).doesNotContain("{대상}");
	}

}
