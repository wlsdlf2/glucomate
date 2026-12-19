package com.glucomate.user.profile;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.ZoneId;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("프로필 수정 규칙")
class ProfilePolicyTest {

	/** 설정값 표: 혈당 입력 20~600, 페어링 식후 창 90~150분 */
	final ProfilePolicy policy = new ProfilePolicy(new ProfileLimits(20, 600, 90, 150));

	static final ProfileSettings CURRENT = new ProfileSettings(ZoneId.of("Asia/Seoul"), new TargetRange(80, 130),
			new TargetRange(null, 180), 120, Theme.SKY);

	@Nested
	@DisplayName("식후 알림 시간 (페어링 식후 창 90~150분)")
	class PostMealAlarm {

		@ParameterizedTest(quoteTextArguments = false, name = "{0}분은 저장할 수 있다")
		@ValueSource(ints = { 90, 120, 150 })
		void accepted(int minutes) {
			assertThat(policy.violations(alarm(minutes))).isEmpty();
		}

		@ParameterizedTest(quoteTextArguments = false, name = "{0}분은 거부한다")
		@ValueSource(ints = { 89, 151 })
		void rejected(int minutes) {
			assertThat(policy.violations(alarm(minutes))).containsExactly("postMealAlarmMinutes");
		}

	}

	@Nested
	@DisplayName("목표 범위 (혈당 입력 범위 20~600)")
	class Target {

		@Test
		@DisplayName("공복 목표 최소 19는 거부한다")
		void fastingMinBelowRange() {
			assertThat(policy.violations(fasting(19, 130))).containsExactly("fastingTarget");
		}

		@Test
		@DisplayName("공복 목표 20 ~ 600은 저장할 수 있다")
		void fastingAtBounds() {
			assertThat(policy.violations(fasting(20, 600))).isEmpty();
		}

		@Test
		@DisplayName("목표 최대 601은 거부한다 (공복 · 식후 모두)")
		void maxAboveRange() {
			assertThat(policy.violations(fasting(80, 601))).containsExactly("fastingTarget");
			assertThat(policy.violations(postMeal(null, 601))).containsExactly("postMealTarget");
		}

		@Test
		@DisplayName("최소와 최대가 같으면 거부한다")
		void minEqualsMax() {
			assertThat(policy.violations(fasting(100, 100))).containsExactly("fastingTarget");
		}

		@Test
		@DisplayName("최소가 최대보다 크면 거부한다")
		void minAboveMax() {
			assertThat(policy.violations(postMeal(200, 180))).containsExactly("postMealTarget");
		}

		@Test
		@DisplayName("식후 목표는 최소를 비워 둘 수 있다")
		void postMealWithoutMin() {
			assertThat(policy.violations(postMeal(null, 180))).isEmpty();
		}

		@Test
		@DisplayName("공복 목표는 최소 · 최대가 모두 있어야 한다")
		void fastingNeedsBoth() {
			assertThat(policy.violations(fasting(null, 130))).containsExactly("fastingTarget");
			assertThat(policy.violations(fasting(80, null))).containsExactly("fastingTarget");
		}

		@Test
		@DisplayName("식후 목표는 최대가 있어야 한다")
		void postMealNeedsMax() {
			assertThat(policy.violations(postMeal(null, null))).containsExactly("postMealTarget");
		}

	}

	@Nested
	@DisplayName("타임존 (IANA 지역 ID)")
	class Timezone {

		@ParameterizedTest(quoteTextArguments = false, name = "{0} 타임존은 저장할 수 있다")
		@ValueSource(strings = { "Asia/Seoul", "America/New_York", "UTC", "Etc/UTC" })
		void accepted(String zone) {
			assertThat(policy.violations(timezone(zone))).isEmpty();
		}

		@ParameterizedTest(quoteTextArguments = false, name = "타임존 \"{0}\"는 거부한다")
		@ValueSource(strings = { "Mars/Base", "+09:00", "GMT+9", "Etc/GMT-9", "" })
		void rejected(String zone) {
			assertThat(policy.violations(timezone(zone))).containsExactly("timezone");
		}

	}

	@Nested
	@DisplayName("화면 테마 (무료 선택)")
	class ThemeChoice {

		@ParameterizedTest(quoteTextArguments = false, name = "{0}은 저장할 수 있다")
		@ValueSource(strings = { "SKY", "PEACH", "LAVENDER", "MINT", "LEMON" })
		void accepted(String theme) {
			assertThat(policy.violations(theme(theme))).isEmpty();
		}

		@ParameterizedTest(quoteTextArguments = false, name = "\"{0}\"은 거부한다")
		@ValueSource(strings = { "PINK", "sky", "" })
		void rejected(String theme) {
			assertThat(policy.violations(theme(theme))).containsExactly("theme");
		}

		@Test
		@DisplayName("테마만 바꾸면 나머지는 그대로다")
		void appliesTheme() {
			assertThat(policy.apply(CURRENT, theme("LEMON"))).isEqualTo(new ProfileSettings(CURRENT.timezone(),
					CURRENT.fastingTarget(), CURRENT.postMealTarget(), CURRENT.postMealAlarmMinutes(), Theme.LEMON));
		}

	}

	@Nested
	@DisplayName("부분 수정")
	class Partial {

		@Test
		@DisplayName("아무 항목도 보내지 않으면 위반이 없다")
		void emptyChange() {
			assertThat(policy.violations(new ProfileChange(null, null, null, null, null))).isEmpty();
		}

		@Test
		@DisplayName("여러 항목이 틀리면 모두 알려준다")
		void reportsAll() {
			var change = new ProfileChange("Mars/Base", new TargetRange(100, 100), null, 89, "PINK");

			assertThat(policy.violations(change))
					.containsExactlyInAnyOrder("timezone", "fastingTarget", "postMealAlarmMinutes", "theme");
		}

		@Test
		@DisplayName("보낸 항목만 바뀌고 나머지는 그대로다")
		void appliesOnlySentFields() {
			var updated = policy.apply(CURRENT, new ProfileChange("America/New_York", null, null, 150, "MINT"));

			assertThat(updated).isEqualTo(new ProfileSettings(ZoneId.of("America/New_York"), CURRENT.fastingTarget(),
					CURRENT.postMealTarget(), 150, Theme.MINT));
		}

		@Test
		@DisplayName("목표 범위는 최소 · 최대를 함께 바꾼다 (식후 최소를 비우는 것도 가능)")
		void replacesTargetRange() {
			var current = new ProfileSettings(ZoneId.of("Asia/Seoul"), new TargetRange(80, 130),
					new TargetRange(100, 180), 120, Theme.SKY);

			var updated = policy.apply(current, postMeal(null, 200));

			assertThat(updated.postMealTarget()).isEqualTo(new TargetRange(null, 200));
			assertThat(updated.fastingTarget()).isEqualTo(new TargetRange(80, 130));
		}

	}

	private static ProfileChange alarm(int minutes) {
		return new ProfileChange(null, null, null, minutes, null);
	}

	private static ProfileChange fasting(Integer min, Integer max) {
		return new ProfileChange(null, new TargetRange(min, max), null, null, null);
	}

	private static ProfileChange postMeal(Integer min, Integer max) {
		return new ProfileChange(null, null, new TargetRange(min, max), null, null);
	}

	private static ProfileChange timezone(String zone) {
		return new ProfileChange(zone, null, null, null, null);
	}

	private static ProfileChange theme(String theme) {
		return new ProfileChange(null, null, null, null, theme);
	}

}
