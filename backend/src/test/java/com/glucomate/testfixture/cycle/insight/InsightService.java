package com.glucomate.testfixture.cycle.insight;

import com.glucomate.testfixture.cycle.mission.MissionService;

/** 위반: insight → mission */
public class InsightService {

	private final MissionService missionService;

	public InsightService(MissionService missionService) {
		this.missionService = missionService;
	}

}
