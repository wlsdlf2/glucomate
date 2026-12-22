package com.glucomate.mission.application;

import java.util.List;
import java.util.Optional;

import com.glucomate.mission.domain.MissionTarget;

/**
 * 저장된 제안의 제목을 AI로 다듬는다. 제안을 채울 때는 사용자 잠금 · 트랜잭션 안이라 외부 AI를 기다리지 않고 템플릿 제목으로 저장하고, 커밋 뒤
 * 잠금 밖에서 이 클래스가 다듬어 아직 제안 · 템플릿 제목 그대로일 때만 바꾼다.
 */
public class MissionTitlePolisher {

	/** 제안을 저장한 트랜잭션이 커밋되면 다듬을 실험. userId는 탈퇴 때 이벤트 기록을 찾아 지우는 데 쓴다 */
	public record Requested(long userId, List<Long> missionIds) {
	}

	/** 실험 읽기 · 조건부 제목 바꾸기 (각각 짧은 트랜잭션) */
	public interface Store {

		/** 아직 제안 상태이면 대상 */
		Optional<MissionTarget> suggestedTarget(long missionId);

		/** 아직 제안이고 제목이 expected일 때만 바꾼다 */
		boolean retitle(long missionId, String expected, String title);

	}

	private final MissionTitles titles;

	private final Store store;

	public MissionTitlePolisher(MissionTitles titles, Store store) {
		this.titles = titles;
		this.store = store;
	}

	public void polish(List<Long> missionIds) {
		for (var id : missionIds) {
			store.suggestedTarget(id).ifPresent(target -> {
				var template = titles.template(target);
				var polished = titles.title(target);
				if (!polished.equals(template)) {
					store.retitle(id, template, polished);
				}
			});
		}
	}

}
