package com.glucomate.testfixture.cycle.mission;

import com.glucomate.testfixture.cycle.insight.InsightService;

/** 위반: mission → insight (insight → mission과 순환) */
public class MissionService {

	private final InsightService insightService;

	public MissionService(InsightService insightService) {
		this.insightService = insightService;
	}

}
