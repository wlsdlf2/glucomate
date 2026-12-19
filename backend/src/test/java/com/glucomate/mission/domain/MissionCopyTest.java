package com.glucomate.mission.domain;

import static com.glucomate.mission.domain.MissionSamples.SETTINGS;
import static com.glucomate.mission.domain.MissionSamples.target;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class MissionCopyTest {

	/** CLAUDE.md '화면 · 알림 · AI 문구에 쓰지 않는 말' */
	static final List<String> BANNED = List.of("예측", "치료", "개선 효과", "위험해요", "비정상", "용량", "복용");

	final MissionCopy copy = new MissionCopy(SETTINGS);

	static Stream<Arguments> titles() {
		return Stream.of(Arguments.of(target(MissionTemplate.M01, MealKind.DINNER), "저녁 탄수화물을 한 단계 줄이면 내 혈당은 어떨까?"),
				Arguments.of(target(MissionTemplate.M01, null), "식사 탄수화물을 한 단계 줄이면 내 혈당은 어떨까?"),
				Arguments.of(target(MissionTemplate.M02, MealKind.LUNCH), "점심 먹고 15분 걸으면 내 혈당은 어떨까?"),
				Arguments.of(target(MissionTemplate.M02, null), "식사하고 15분 걸으면 내 혈당은 어떨까?"),
				Arguments.of(new MissionTarget(MissionTemplate.M03, null, "MENU:7", "짜장면", null),
						"짜장면 대신 다른 메뉴를 먹으면 내 혈당은 어떨까?"),
				Arguments.of(target(MissionTemplate.M04, MealKind.BREAKFAST), "아침 먹고 2시간 뒤 혈당을 재 보면 어떨까?"),
				Arguments.of(target(MissionTemplate.M04, null), "식사하고 2시간 뒤 혈당을 재 보면 어떨까?"),
				Arguments.of(new MissionTarget(MissionTemplate.M05, null, "AFTERNOON", "오후", new HourRange(12, 18)),
						"오후에 혈당을 한 번 더 재 보면 어떨까?"),
				Arguments.of(target(MissionTemplate.M06, null), "일어나서 공복 혈당을 재 보면 어떨까?"),
				Arguments.of(new MissionTarget(MissionTemplate.M07, MealKind.DINNER, "DINNER_TIME", null, null),
						"저녁을 20시 전에 끝내면 다음 날 공복 혈당은 어떨까?"),
				Arguments.of(new MissionTarget(MissionTemplate.M07, MealKind.DINNER, "DINNER_CARBS", null, null),
						"저녁 탄수화물을 줄이면 다음 날 공복 혈당은 어떨까?"));
	}

	@ParameterizedTest(name = "{1}")
	@MethodSource("titles")
	@DisplayName("실험 제목은 질문형 템플릿 문구")
	void title(MissionTarget target, String expected) {
		assertThat(copy.title(target)).isEqualTo(expected);
	}

	@ParameterizedTest(name = "{1}")
	@MethodSource("titles")
	@DisplayName("제목에 쓰지 않는 말이 없다")
	void noBannedWords(MissionTarget target, String ignored) {
		assertThat(copy.title(target)).doesNotContain(BANNED);
	}

	@Test
	@DisplayName("걷기 시간 · 식후 측정 시각은 설정값으로 쓴다 (60분 단위가 아니면 분으로)")
	void numbersFromSettings() {
		var other = new MissionCopy(new MissionSettings(2, 3, 7, 3, 2, 30, 3, 10, 60, 19, 70, 20, 90));

		assertThat(other.title(target(MissionTemplate.M02, MealKind.LUNCH))).isEqualTo("점심 먹고 20분 걸으면 내 혈당은 어떨까?");
		assertThat(other.title(target(MissionTemplate.M04, null))).isEqualTo("식사하고 90분 뒤 혈당을 재 보면 어떨까?");
		assertThat(other.title(new MissionTarget(MissionTemplate.M07, MealKind.DINNER, "DINNER_TIME", null, null)))
			.isEqualTo("저녁을 19시 전에 끝내면 다음 날 공복 혈당은 어떨까?");
	}

	@ParameterizedTest(name = "{1}")
	@MethodSource("titles")
	@DisplayName("AI에 보내는 제목 틀은 대상 이름(끼니 · 메뉴 · 시간대)을 {대상}으로 비우고, 채우면 원래 제목이 된다")
	void titleFrame(MissionTarget target, String expected) {
		var frame = copy.titleFrame(target);

		assertThat(frame.text()).doesNotContain("짜장면", "오후", "아침", "점심");
		assertThat(frame.fill(frame.text())).isEqualTo(expected);
	}

	@Test
	@DisplayName("기록 습관 실험의 근거 문구는 인사이트 대신 기록 안내")
	void habitReason() {
		assertThat(copy.habitReason()).isEqualTo("기록이 쌓이면 내 기록에 맞춘 실험을 골라 드려요");
	}

}
