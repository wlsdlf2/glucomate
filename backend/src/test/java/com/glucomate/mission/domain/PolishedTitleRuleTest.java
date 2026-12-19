package com.glucomate.mission.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PolishedTitleRuleTest {

	final PolishedTitleRule rule = new PolishedTitleRule(40);

	static final String TEMPLATE = "{대상} 탄수화물을 한 단계 줄이면 내 혈당은 어떨까?";

	@Test
	@DisplayName("대상 자리를 그대로 한 번 두고 질문으로 끝나면 쓴다")
	void accepted() {
		assertThat(rule.accept(TEMPLATE, "{대상} 탄수화물을 조금 줄여 보면 내 혈당은 어떨까?")).isTrue();
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "탄수화물을 조금 줄여 보면 어떨까?", "{대상} {대상} 탄수화물을 줄이면 어떨까?" })
	@DisplayName("대상 자리가 없거나 두 번 이상이면 쓰지 않는다")
	void placeholderCount(String candidate) {
		assertThat(rule.accept(TEMPLATE, candidate)).isFalse();
	}

	@Test
	@DisplayName("템플릿에 대상 자리가 없으면 다듬은 문장에도 없어야 한다")
	void noPlaceholderInTemplate() {
		assertThat(rule.accept("일어나서 공복 혈당을 재 보면 어떨까?", "아침에 일어나 공복 혈당을 재 볼까?")).isTrue();
		assertThat(rule.accept("일어나서 공복 혈당을 재 보면 어떨까?", "{대상} 공복 혈당을 재 볼까?")).isFalse();
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "예측", "치료", "개선 효과", "위험해요", "비정상", "용량", "복용" })
	@DisplayName("쓰지 않는 말이 들어 있으면 쓰지 않는다")
	void bannedWords(String word) {
		assertThat(rule.accept(TEMPLATE, "{대상} 탄수화물 " + word + " 어떨까?")).isFalse();
	}

	@ParameterizedTest(name = "템플릿 \"{0}\" → \"{1}\": {2}")
	@CsvSource(delimiter = '|', value = { "{대상} 먹고 15분 걸으면 어떨까?|{대상} 먹고 15분만 걸어 볼까?|true",
			"{대상} 먹고 15분 걸으면 어떨까?|{대상} 먹고 20분 걸어 볼까?|false",
			"{대상} 탄수화물을 줄이면 어떨까?|{대상} 탄수화물을 1단계 줄여 볼까?|false" })
	@DisplayName("숫자는 템플릿과 같아야 한다 (없던 숫자 · 바뀐 숫자는 쓰지 않음)")
	void numbers(String template, String candidate, boolean expected) {
		assertThat(rule.accept(template, candidate)).isEqualTo(expected);
	}

	@Test
	@DisplayName("비었거나 너무 길거나 질문으로 끝나지 않거나 여러 줄이면 쓰지 않는다")
	void shape() {
		assertThat(rule.accept(TEMPLATE, null)).isFalse();
		assertThat(rule.accept(TEMPLATE, "  ")).isFalse();
		assertThat(rule.accept(TEMPLATE, "{대상} " + "아주 ".repeat(20) + "어떨까?")).isFalse();
		assertThat(rule.accept(TEMPLATE, "{대상} 탄수화물을 줄여 보세요.")).isFalse();
		assertThat(rule.accept(TEMPLATE, "{대상} 탄수화물을\n줄여 볼까?")).isFalse();
	}

	@Test
	@DisplayName("앞뒤 공백 · 따옴표는 걷어 내고 본다")
	void trims() {
		assertThat(rule.clean("  \"{대상} 탄수화물을 줄여 볼까?\" ")).isEqualTo("{대상} 탄수화물을 줄여 볼까?");
	}

}
