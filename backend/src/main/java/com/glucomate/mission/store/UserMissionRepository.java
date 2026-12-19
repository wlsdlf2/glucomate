package com.glucomate.mission.store;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.glucomate.mission.domain.MissionStatus;

import jakarta.persistence.LockModeType;

public interface UserMissionRepository extends JpaRepository<UserMission, Long> {

	/** 아직 제안이고 제목이 expected 그대로일 때만 바꾼다 (AI 다듬기, 그 사이 상태가 바뀌었으면 0) */
	@org.springframework.data.jpa.repository.Modifying
	@Query("update UserMission m set m.title = :title, m.updatedAt = :now "
			+ "where m.id = :id and m.status = com.glucomate.mission.domain.MissionStatus.SUGGESTED and m.title = :expected")
	int retitle(long id, String expected, String title, Instant now);

	/** 사용자의 그 상태 실험, 잠금 (같은 사용자의 진행 계산 · 수락이 겹치지 않게) */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select m from UserMission m where m.userId = :userId and m.status in :statuses order by m.id")
	List<UserMission> findForUpdate(Long userId, Collection<MissionStatus> statuses);

	boolean existsByUserIdAndStatus(Long userId, MissionStatus status);

	@Query("select distinct m.userId from UserMission m where m.status = 'IN_PROGRESS' and m.endsAt <= :now")
	List<Long> findUserIdsWithEndedInProgress(Instant now);

	Optional<UserMission> findByIdAndUserId(Long id, Long userId);

	List<UserMission> findByUserIdAndStatusOrderById(Long userId, MissionStatus status);

	List<UserMission> findByUserIdAndSuggestedOn(Long userId, java.time.LocalDate suggestedOn);

	long countByUserIdAndStatus(Long userId, MissionStatus status);

	@Query("select m from UserMission m where m.userId = :userId and m.status in :statuses order by m.id desc")
	List<UserMission> findByStatuses(Long userId, Collection<MissionStatus> statuses, Limit limit);

}
