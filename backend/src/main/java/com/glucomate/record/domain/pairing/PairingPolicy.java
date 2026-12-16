package com.glucomate.record.domain.pairing;

import java.time.Duration;

/**
 * 페어링 기준값. 값은 설정값 표의 glucomate.pairing.* 키에서 온다.
 *
 * @param beforeWindow 식전 값 창: 식사 이 시간 전 ~ 식사 시각
 * @param afterMin 식후 값 창 시작 (포함)
 * @param afterMax 식후 값 창 끝 (포함)
 * @param afterTarget 식후 후보가 여럿일 때 이 시간에 가장 가까운 값을 고른다
 * @param breakfastUsesFasting 아침 식전 값이 없으면 그날 공복 값을 쓸지
 */
public record PairingPolicy(
		Duration beforeWindow,
		Duration afterMin,
		Duration afterMax,
		Duration afterTarget,
		boolean breakfastUsesFasting) {
}
