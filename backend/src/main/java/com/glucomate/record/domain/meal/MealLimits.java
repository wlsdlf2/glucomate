package com.glucomate.record.domain.meal;

import java.time.Duration;

/**
 * 식사 기록 입력의 허용 범위.
 *
 * @param menuMaxLength 메뉴 최대 글자 수 (meal.menu-max-length)
 * @param carbsMaxG 탄수화물 최대 g (meal.carbs-max-g)
 * @param futureTolerance 서버 시각보다 미래로 허용하는 기기 시계 오차 (record.future-tolerance)
 */
public record MealLimits(int menuMaxLength, int carbsMaxG, Duration futureTolerance) {

}
