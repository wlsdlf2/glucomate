package com.glucomate.support;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 로그에 혈당 수치가 남지 않았는지 검사하는 도우미 (CLAUDE.md 건강정보 규칙).
 *
 * <p>
 * 로그에는 수치와 상관없는 숫자(로그 시각의 밀리초, 프로세스 ID, traceId의 16진수)가 섞여 있어, 그냥 문자열로 찾으면 우연히
 * 겹칠 때 간헐적으로 실패한다. 그런 부분을 지운 뒤, 앞뒤가 다른 숫자 · 글자로 이어지지 않는 독립된 숫자로만 찾는다.
 */
public final class LogAssertions {

	/** Spring Boot 로그 줄의 머리: 시각, 레벨, 프로세스 ID, 앱 이름, 스레드, traceId, 로거 이름까지 */
	private static final String LINE_PREFIX = "(?m)^\\d{4}-\\d{2}-\\d{2}[T ]\\S+\\s+[A-Z]+\\s+\\d+\\s+---\\s.*?\\s:\\s";

	private static final String TRACE_ID = "\\[[0-9a-f]{16,32}\\]";

	private static final String TIMESTAMP = "\\d{4}-\\d{2}-\\d{2}[T ]\\d{2}:\\d{2}:\\d{2}[.,]\\d+\\S*";

	private LogAssertions() {
	}

	/** 로그에 이 수치가 독립된 숫자로 들어 있지 않다 */
	public static void assertNoValue(String log, int value) {
		assertThat(withoutNoise(log)).doesNotContainPattern("\\b" + value + "\\b");
	}

	/** 수치와 상관없는 숫자가 들어 있는 로그 줄 머리 · traceId · 시각을 지운다 */
	static String withoutNoise(String log) {
		return log.replaceAll(LINE_PREFIX, "").replaceAll(TRACE_ID, "").replaceAll(TIMESTAMP, "");
	}

}
