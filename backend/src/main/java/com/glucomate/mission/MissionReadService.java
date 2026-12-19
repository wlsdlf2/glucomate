package com.glucomate.mission;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.mission.domain.MissionStatus;
import com.glucomate.mission.store.MissionAttemptRepository;
import com.glucomate.mission.store.UserMissionRepository;

/** 다른 모듈이 읽는 실험 정보 (notification의 실험 알림) */
@Service
@Transactional(readOnly = true)
public class MissionReadService {

	private final UserMissionRepository missions;

	private final MissionAttemptRepository attempts;

	MissionReadService(UserMissionRepository missions, MissionAttemptRepository attempts) {
		this.missions = missions;
		this.attempts = attempts;
	}

	/** 진행 중인 끼니 실험(식사를 '실험에 넣기'로 연결하는 실험)과 오늘 했는지 */
	public List<MealReminder> mealReminders(long userId, LocalDate today) {
		return missions.findByUserIdAndStatusOrderById(userId, MissionStatus.IN_PROGRESS)
			.stream()
			.filter(m -> m.target().template().linksMeal() && m.target().mealType() != null)
			.map(m -> new MealReminder(m.getId(), m.target().mealType().name(),
					attempts.findByUserMissionIdOrderByLocalDate(m.getId())
						.stream()
						.anyMatch(a -> a.getLocalDate().equals(today))))
			.toList();
	}

	public record MealReminder(long missionId, String mealType, boolean performedToday) {
	}

}
