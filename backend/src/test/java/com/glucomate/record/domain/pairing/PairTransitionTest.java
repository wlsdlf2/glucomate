package com.glucomate.record.domain.pairing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 다시 계산하기 전 · 후의 짝 비교. 바뀌었을 때만 저장하고, 짝이 없다가 생겼을 때만 MealPaired를 발행한다.
 */
@DisplayName("짝 상태 변화")
class PairTransitionTest {

	static final PairState PAIRED = new PairState(10L, 20L, 45, false, false);

	static final Optional<PairState> NONE = Optional.empty();

	@Test
	@DisplayName("짝이 없다가 생기면 새 짝이고 바뀐 것이다")
	void newlyPaired() {
		var transition = new PairTransition(NONE, Optional.of(PAIRED));

		assertThat(transition.newlyPaired()).isTrue();
		assertThat(transition.changed()).isTrue();
	}

	@Test
	@DisplayName("같은 짝이 그대로면 새 짝도 아니고 바뀐 것도 아니다")
	void unchanged() {
		var transition = new PairTransition(Optional.of(PAIRED), Optional.of(new PairState(10L, 20L, 45, false, false)));

		assertThat(transition.newlyPaired()).isFalse();
		assertThat(transition.changed()).isFalse();
	}

	@Test
	@DisplayName("식후 값만 바뀌면 새 짝은 아니지만 바뀐 것이다")
	void afterChanged() {
		var transition = new PairTransition(Optional.of(PAIRED), Optional.of(new PairState(10L, 21L, 60, false, false)));

		assertThat(transition.newlyPaired()).isFalse();
		assertThat(transition.changed()).isTrue();
	}

	@Test
	@DisplayName("식후 운동 여부만 바뀌어도 바뀐 것이다")
	void exerciseChanged() {
		var transition = new PairTransition(Optional.of(PAIRED), Optional.of(new PairState(10L, 20L, 45, true, false)));

		assertThat(transition.changed()).isTrue();
	}

	@Test
	@DisplayName("사이에 다른 식사 있음만 바뀌어도 바뀐 것이다")
	void otherMealChanged() {
		var transition = new PairTransition(Optional.of(PAIRED), Optional.of(new PairState(10L, 20L, 45, false, true)));

		assertThat(transition.changed()).isTrue();
	}

	@Test
	@DisplayName("짝이 풀리면 새 짝은 아니지만 바뀐 것이다")
	void unpaired() {
		var transition = new PairTransition(Optional.of(PAIRED), NONE);

		assertThat(transition.newlyPaired()).isFalse();
		assertThat(transition.changed()).isTrue();
	}

	@Test
	@DisplayName("짝이 계속 없으면 새 짝도 아니고 바뀐 것도 아니다")
	void stillNone() {
		var transition = new PairTransition(NONE, NONE);

		assertThat(transition.newlyPaired()).isFalse();
		assertThat(transition.changed()).isFalse();
	}

	@Test
	@DisplayName("지금 짝이 있는지와 전에 있었는지를 알려 준다 (식후 알림 계산용)")
	void pairedFlags() {
		var transition = new PairTransition(Optional.of(PAIRED), NONE);

		assertThat(transition.pairedBefore()).isTrue();
		assertThat(transition.pairedNow()).isFalse();
	}

}
