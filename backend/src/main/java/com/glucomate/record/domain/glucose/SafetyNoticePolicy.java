package com.glucomate.record.domain.glucose;

import java.util.Optional;

/**
 * 수치에 따른 안내 코드. Spring · DB에 의존하지 않는다.
 *
 * <p>안내 화면을 띄우기 위한 것이고, 보상 · 판정에는 쓰지 않는다.
 */
public class SafetyNoticePolicy {

	private final int lowThreshold;

	private final int highThreshold;

	/**
	 * @param lowThreshold 이 값 미만이면 낮은 수치 (safety.low-threshold)
	 * @param highThreshold 이 값 이상이면 매우 높은 수치 (safety.high-threshold)
	 */
	public SafetyNoticePolicy(int lowThreshold, int highThreshold) {
		this.lowThreshold = lowThreshold;
		this.highThreshold = highThreshold;
	}

	public Optional<SafetyNotice> noticeFor(int valueMgDl) {
		if (valueMgDl < lowThreshold) {
			return Optional.of(SafetyNotice.LOW_GLUCOSE);
		}
		if (valueMgDl >= highThreshold) {
			return Optional.of(SafetyNotice.VERY_HIGH_GLUCOSE);
		}
		return Optional.empty();
	}

}
