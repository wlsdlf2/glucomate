package com.glucomate.record.glucose;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface GlucoseRecordRepository extends JpaRepository<GlucoseRecord, Long> {

	Optional<GlucoseRecord> findByUserIdAndClientRequestId(Long userId, UUID clientRequestId);

	/** 그 사용자의 삭제되지 않은 기록. 남의 기록 · 삭제한 기록은 빈 값 (404) */
	Optional<GlucoseRecord> findByIdAndUserIdAndDeletedAtIsNull(Long id, Long userId);

	/** 그 사용자의 삭제되지 않은 기록 중 이 ID들 (타임라인의 자정을 넘는 짝) */
	List<GlucoseRecord> findByIdInAndUserIdAndDeletedAtIsNull(Collection<Long> ids, Long userId);

	/** 기간 [from, to)의 삭제되지 않은 공복 기록, (시각, ID) 오름차순 */
	@Query("""
			select r from GlucoseRecord r
			where r.userId = :userId and r.deletedAt is null
			  and r.context = com.glucomate.record.domain.glucose.GlucoseContext.FASTING
			  and r.measuredAt >= :from and r.measuredAt < :to
			order by r.measuredAt, r.id""")
	List<GlucoseRecord> findFasting(Long userId, Instant from, Instant to);

	/** 기간 [from, to)의 삭제되지 않은 기록의 측정 시각 */
	@Query("""
			select r.measuredAt from GlucoseRecord r
			where r.userId = :userId and r.deletedAt is null and r.measuredAt >= :from and r.measuredAt < :to""")
	List<Instant> findMeasuredTimes(Long userId, Instant from, Instant to);

	/** 측정 시각이 [from, until)인 삭제되지 않은 기록, (시각, ID) 오름차순 (페어링 다시 계산용) */
	@Query("""
			select r from GlucoseRecord r
			where r.userId = :userId and r.deletedAt is null and r.measuredAt >= :from and r.measuredAt < :until
			order by r.measuredAt, r.id""")
	List<GlucoseRecord> findInRange(Long userId, Instant from, Instant until);

	/** 기간 [from, to)의 첫 페이지, (시각, ID) 내림차순 */
	@Query("""
			select r from GlucoseRecord r
			where r.userId = :userId and r.deletedAt is null and r.measuredAt >= :from and r.measuredAt < :to
			order by r.measuredAt desc, r.id desc""")
	List<GlucoseRecord> findPage(Long userId, Instant from, Instant to, Limit limit);

	/** 기간 [from, to)에서 커서(시각, ID)보다 앞선 기록, (시각, ID) 내림차순 */
	@Query("""
			select r from GlucoseRecord r
			where r.userId = :userId and r.deletedAt is null and r.measuredAt >= :from and r.measuredAt < :to
			  and (r.measuredAt < :cursorAt or (r.measuredAt = :cursorAt and r.id < :cursorId))
			order by r.measuredAt desc, r.id desc""")
	List<GlucoseRecord> findPageAfter(Long userId, Instant from, Instant to, Instant cursorAt, Long cursorId, Limit limit);


	@Query("select distinct r.userId from GlucoseRecord r where r.deletedAt is null and r.measuredAt >= :since")
	List<Long> findUserIdsMeasuredSince(Instant since);

	@Query("select max(r.createdAt) from GlucoseRecord r where r.userId = :userId and r.deletedAt is null")
	Instant findLastCreatedAt(long userId);

}
