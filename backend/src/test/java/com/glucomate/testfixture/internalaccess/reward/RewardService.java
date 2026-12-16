package com.glucomate.testfixture.internalaccess.reward;

import com.glucomate.testfixture.internalaccess.record.internal.GlucoseRepository;

/** 위반: 다른 모듈의 리포지토리를 직접 쓴다 */
public class RewardService {

	private final GlucoseRepository glucoseRepository;

	public RewardService(GlucoseRepository glucoseRepository) {
		this.glucoseRepository = glucoseRepository;
	}

}
