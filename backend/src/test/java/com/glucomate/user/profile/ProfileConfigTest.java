package com.glucomate.user.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.ZoneId;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("프로필 기본값 설정")
class ProfileConfigTest {

	final ProfileConfig config = new ProfileConfig();

	final ProfilePolicy policy = new ProfilePolicy(new ProfileLimits(20, 600, 90, 150));

	@Test
	@DisplayName("기본값이 허용 범위 안이면 그대로 쓴다")
	void validDefaults() {
		var defaults = config.defaultProfileSettings(policy, "Asia/Seoul", 80, 130, 180, 120);

		assertThat(defaults).isEqualTo(new ProfileSettings(ZoneId.of("Asia/Seoul"), new TargetRange(80, 130),
				new TargetRange(null, 180), 120, Theme.SKY));
	}

	@Test
	@DisplayName("식후 알림 기본값이 페어링 창 밖이면(60분) 앱이 시작하지 않는다")
	void alarmOutsideWindow() {
		assertThatThrownBy(() -> config.defaultProfileSettings(policy, "Asia/Seoul", 80, 130, 180, 60))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("postMealAlarmMinutes");
	}

	@Test
	@DisplayName("목표 범위 기본값이 잘못되면(최소 >= 최대) 앱이 시작하지 않는다")
	void invalidTarget() {
		assertThatThrownBy(() -> config.defaultProfileSettings(policy, "Asia/Seoul", 130, 80, 180, 120))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("fastingTarget");
	}

	@Test
	@DisplayName("타임존 기본값이 고정 오프셋이면 앱이 시작하지 않는다")
	void fixedOffsetZone() {
		assertThatThrownBy(() -> config.defaultProfileSettings(policy, "GMT+9", 80, 130, 180, 120))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("timezone");
	}

}
