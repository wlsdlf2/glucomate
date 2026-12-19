package com.glucomate.mission.domain;

/**
 * 실험 상태 (기능 명세 F-06). 수락하면 바로 진행 중이라 ACCEPTED는 저장하지 않는다 (docs/decisions.md).
 */
public enum MissionStatus {

	SUGGESTED, IN_PROGRESS, COMPLETED, FAILED, EXPIRED, DISMISSED;

	/** 끝나서 결과를 볼 수 있는 상태 */
	public boolean ended() {
		return this == COMPLETED || this == FAILED;
	}

}
