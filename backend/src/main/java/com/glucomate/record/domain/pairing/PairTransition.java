package com.glucomate.record.domain.pairing;

import java.util.Optional;

/**
 * 다시 계산하기 전 · 후의 짝. 바뀌었을 때만 저장하고, 짝이 없다가 생겼을 때만 MealPaired를 발행한다.
 */
public record PairTransition(Optional<PairState> before, Optional<PairState> after) {

	public boolean newlyPaired() {
		return before.isEmpty() && after.isPresent();
	}

	public boolean changed() {
		return !before.equals(after);
	}

	public boolean pairedBefore() {
		return before.isPresent();
	}

	public boolean pairedNow() {
		return after.isPresent();
	}

}
