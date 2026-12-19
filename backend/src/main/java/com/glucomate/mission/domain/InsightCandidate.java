package com.glucomate.mission.domain;

import java.util.List;

/**
 * 제안의 근거가 될 활성 인사이트 (insight 공개 서비스에서 읽은 값).
 *
 * @param type I-01 ~ I-07
 * @param groups 비교 그룹 (value는 평균 상승폭 · 공복 평균 mg/dL, I-05는 범위 밖 비율 %)
 */
public record InsightCandidate(long id, String type, String subjectKey, String headline, List<Group> groups) {

	public record Group(String key, String label, int value, int count) {
	}

}
