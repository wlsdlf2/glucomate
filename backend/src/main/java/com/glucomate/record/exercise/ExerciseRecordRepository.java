package com.glucomate.record.exercise;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ExerciseRecordRepository extends JpaRepository<ExerciseRecord, Long> {

	Optional<ExerciseRecord> findByUserIdAndClientRequestId(Long userId, UUID clientRequestId);

	/** 그 사용자의 삭제되지 않은 기록. 남의 기록 · 삭제한 기록은 빈 값 (404) */
	Optional<ExerciseRecord> findByIdAndUserIdAndDeletedAtIsNull(Long id, Long userId);

	/** 시작 시각이 [from, until)인 삭제되지 않은 운동, (시각, ID) 오름차순 (타임라인용) */
	@Query("""
			select r from ExerciseRecord r
			where r.userId = :userId and r.deletedAt is null and r.startedAt >= :from and r.startedAt < :until
			order by r.startedAt, r.id""")
	List<ExerciseRecord> findInRange(Long userId, Instant from, Instant until);

	/** 시작 시각이 [from, until)인 삭제되지 않은 운동의 시작 시각 (식후 운동 여부 계산용) */
	@Query("""
			select r.startedAt from ExerciseRecord r
			where r.userId = :userId and r.deletedAt is null and r.startedAt >= :from and r.startedAt < :until""")
	List<Instant> findStartTimes(Long userId, Instant from, Instant until);

	/** 기간 [from, to)의 첫 페이지, (시각, ID) 내림차순 */
	@Query("""
			select r from ExerciseRecord r
			where r.userId = :userId and r.deletedAt is null and r.startedAt >= :from and r.startedAt < :to
			order by r.startedAt desc, r.id desc""")
	List<ExerciseRecord> findPage(Long userId, Instant from, Instant to, Limit limit);

	/** 기간 [from, to)에서 커서(시각, ID)보다 앞선 기록, (시각, ID) 내림차순 */
	@Query("""
			select r from ExerciseRecord r
			where r.userId = :userId and r.deletedAt is null and r.startedAt >= :from and r.startedAt < :to
			  and (r.startedAt < :cursorAt or (r.startedAt = :cursorAt and r.id < :cursorId))
			order by r.startedAt desc, r.id desc""")
	List<ExerciseRecord> findPageAfter(Long userId, Instant from, Instant to, Instant cursorAt, Long cursorId, Limit limit);


	@Query("select distinct r.userId from ExerciseRecord r where r.deletedAt is null and r.startedAt >= :since")
	List<Long> findUserIdsStartedSince(Instant since);

	@Query("select max(r.createdAt) from ExerciseRecord r where r.userId = :userId and r.deletedAt is null")
	Instant findLastCreatedAt(long userId);

}
