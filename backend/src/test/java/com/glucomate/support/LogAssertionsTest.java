package com.glucomate.support;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("로그 수치 검사 도우미")
class LogAssertionsTest {

	@Test
	@DisplayName("로그 시각의 밀리초 · 프로세스 ID · traceId에 같은 숫자가 있어도 통과한다")
	void ignoresNoise() {
		var log = "2026-12-18T07:49:24.487Z  INFO 487 --- [glucomate] [main-487] [4870000000000000487a] c.g.Foo : 요청 처리 완료\n"
				+ "다음 줄 시각 2026-12-18T07:49:25.4873Z";

		assertThatCode(() -> LogAssertions.assertNoValue(log, 487)).doesNotThrowAnyException();
	}

	@Test
	@DisplayName("메시지에 수치가 독립된 숫자로 있으면 실패한다")
	void detectsValueInMessage() {
		var log = "2026-12-18T07:49:24.100Z  WARN 2609 --- [glucomate] [main] [] c.g.Foo : valueMgDl=487 거부";

		assertThatThrownBy(() -> LogAssertions.assertNoValue(log, 487)).isInstanceOf(AssertionError.class);
	}

	@Test
	@DisplayName("머리가 없는 줄(예외 메시지 등)의 수치도 찾는다")
	void detectsValueWithoutPrefix() {
		assertThatThrownBy(() -> LogAssertions.assertNoValue("java.lang.IllegalStateException: 487 out of range", 487))
			.isInstanceOf(AssertionError.class);
	}

	@Test
	@DisplayName("더 긴 숫자의 일부는 수치로 보지 않는다 (예: 4870)")
	void partOfLongerNumber() {
		assertThatCode(() -> LogAssertions.assertNoValue("count=4870 id=1487", 487)).doesNotThrowAnyException();
	}

}
