package com.glucomate.record.domain.pairing;

/**
 * 저장하는 짝의 내용. 다시 계산한 결과와 저장된 짝을 비교할 때 쓴다.
 *
 * @param beforeGlucoseId 식전 값(또는 아침의 공복 값). 없으면 null
 * @param riseMgDl 식후 - 식전. 식전 값이 없으면 null
 * @param otherMealBetween 식사 ~ 식후 측정 사이에 다른 식사가 있었는지
 */
public record PairState(Long beforeGlucoseId, long afterGlucoseId, Integer riseMgDl, boolean exerciseAfterMeal,
		boolean otherMealBetween) {

}
