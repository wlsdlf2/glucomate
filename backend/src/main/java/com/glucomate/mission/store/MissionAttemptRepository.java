package com.glucomate.mission.store;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MissionAttemptRepository extends JpaRepository<MissionAttempt, Long> {

	List<MissionAttempt> findByUserMissionIdOrderByLocalDate(Long userMissionId);

}
