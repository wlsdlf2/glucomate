package com.glucomate.testfixture.publicaccess.reward;

import com.glucomate.testfixture.publicaccess.record.RecordService;

/** 허용: 다른 모듈의 공개 서비스를 쓴다 */
public class RewardService {

	private final RecordService recordService;

	public RewardService(RecordService recordService) {
		this.recordService = recordService;
	}

}
