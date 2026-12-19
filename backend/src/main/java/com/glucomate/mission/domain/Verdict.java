package com.glucomate.mission.domain;

/**
 * 실험 결과 판정. IMPROVED · NO_CLEAR_DIFFERENCE · NOT_ENOUGH_DATA는 API 명세, HIGHER(실험 때 더 오름) · HABIT(기록 습관
 * 실험, 비교 없음)은 더한 값 (docs/decisions.md)
 */
public enum Verdict {

	IMPROVED, HIGHER, NO_CLEAR_DIFFERENCE, NOT_ENOUGH_DATA, HABIT

}
