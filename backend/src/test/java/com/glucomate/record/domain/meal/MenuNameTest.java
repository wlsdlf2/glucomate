package com.glucomate.record.domain.meal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("메뉴 이름 정규화 (즐겨찾기 묶음)")
class MenuNameTest {

	@ParameterizedTest(name = "\"{0}\" → {1}")
	@CsvSource(delimiter = '|', value = { "제육 덮밥|제육덮밥", "제육덮밥|제육덮밥", "'  제육  덮밥 '|제육덮밥",
			"Pasta|pasta", "'Chicken Salad'|chickensalad", "'김치\t찌개'|김치찌개", "'된장\u3000찌개'|된장찌개", "'순두부\u00A0찌개'|순두부찌개",
			"'\u3000비빔밥\u00A0'|비빔밥" })
	@DisplayName("띄어쓰기 · 앞뒤 공백 · 영문 대소문자만 다른 메뉴는 같은 이름이다")
	void normalized(String menu, String key) {
		assertThat(MenuName.keyOf(menu)).contains(key);
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = { "", "   ", "\t" })
	@DisplayName("메뉴가 비어 있으면 즐겨찾기로 묶지 않는다")
	void blank(String menu) {
		assertThat(MenuName.keyOf(menu)).isEmpty();
	}
}
