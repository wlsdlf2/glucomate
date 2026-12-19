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
