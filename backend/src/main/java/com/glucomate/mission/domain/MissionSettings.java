package com.glucomate.mission.domain;

/**
 * 실험 규칙의 값 (설정값 표 3절). 값은 glucomate.mission.* 설정 키에서 온다.
 *
 * @param lowFrequencyTargetCount 측정 빈도 '하루 1회 미만'일 때 측정 실험의 목표 횟수
 * @param walkAfterMealMinutes M-02: 식사 뒤 이 시간 안(포함)에 시작한 운동
 * @param earlyDinnerCutoffHour M-07 저녁 시각: 이 시각 전에 먹은 저녁
 * @param lowThreshold 저혈당 기준 (glucomate.safety.low-threshold): 이 값 미만은 결과 표본에서만 뺀다
 * @param walkSuggestedMinutes M-02 제목의 걷기 시간 (판정은 walkAfterMealMinutes 안에 시작한 운동이면 길이와 무관)
 * @param postMealTargetMinutes M-04 제목의 식후 측정 시각 (glucomate.pairing.after-target-minutes)
 */
public record MissionSettings(int maxConcurrent, int maxSuggestionsPerDay, int defaultDays, int defaultTargetCount,
		int lowFrequencyTargetCount, int baselineWindowDays, int resultMinSamples, int resultMinDiff,
		int walkAfterMealMinutes, int earlyDinnerCutoffHour, int lowThreshold, int walkSuggestedMinutes,
		int postMealTargetMinutes) {

	public MissionSettings {
		positive(maxConcurrent, "max-concurrent");
		positive(maxSuggestionsPerDay, "max-suggestions-per-day");
		positive(defaultDays, "default-days");
		positive(defaultTargetCount, "default-target-count");
		positive(lowFrequencyTargetCount, "low-frequency-target-count");
		positive(baselineWindowDays, "baseline-window-days");
		positive(resultMinSamples, "result.min-samples");
		positive(resultMinDiff, "result.min-diff-mg-dl");
		positive(walkAfterMealMinutes, "walk.after-meal-minutes");
		positive(lowThreshold, "low-threshold");
		positive(walkSuggestedMinutes, "walk.suggested-minutes");
		positive(postMealTargetMinutes, "post-meal-target-minutes");
		if (defaultTargetCount > defaultDays) {
			throw invalid("default-target-count");
		}
		if (lowFrequencyTargetCount > defaultTargetCount) {
			throw invalid("low-frequency-target-count");
		}
		if (earlyDinnerCutoffHour < 0 || earlyDinnerCutoffHour > 23) {
			throw invalid("early-dinner-cutoff-hour");
		}
	}

	private static void positive(int value, String key) {
		if (value < 1) {
			throw invalid(key);
		}
	}

	private static IllegalArgumentException invalid(String key) {
		return new IllegalArgumentException("glucomate.mission." + key + " 값이 맞지 않습니다");
	}

}
