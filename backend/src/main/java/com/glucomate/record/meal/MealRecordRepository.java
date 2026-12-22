package com.glucomate.record.meal;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MealRecordRepository extends JpaRepository<MealRecord, Long> {

	Optional<MealRecord> findByUserIdAndClientRequestId(Long userId, UUID clientRequestId);

	/** 그 사용자의 삭제되지 않은 기록. 남의 기록 · 삭제한 기록은 빈 값 (404) */
	Optional<MealRecord> findByIdAndUserIdAndDeletedAtIsNull(Long id, Long userId);

	/** 그 시각 또는 그 전의 삭제되지 않은 식사 중 가장 늦은 식사 시각. 없으면 null */
	@Query("""
			select max(r.eatenAt) from MealRecord r
			where r.userId = :userId and r.deletedAt is null and r.eatenAt <= :at""")
	Instant findLastEatenAtOnOrBefore(Long userId, Instant at);

	/** 식사 시각이 [from, until)인 삭제되지 않은 식사, (시각, ID) 오름차순 (페어링 다시 계산용) */
	@Query("""
			select r from MealRecord r
			where r.userId = :userId and r.deletedAt is null and r.eatenAt >= :from and r.eatenAt < :until
			order by r.eatenAt, r.id""")
	List<MealRecord> findInRange(Long userId, Instant from, Instant until);

	/** 기간 [from, to)의 첫 페이지, (시각, ID) 내림차순 */
	@Query("""
			select r from MealRecord r
			where r.userId = :userId and r.deletedAt is null and r.eatenAt >= :from and r.eatenAt < :to
			order by r.eatenAt desc, r.id desc""")
	List<MealRecord> findPage(Long userId, Instant from, Instant to, Limit limit);

	/** 기간 [from, to)에서 커서(시각, ID)보다 앞선 기록, (시각, ID) 내림차순 */
	@Query("""
			select r from MealRecord r
			where r.userId = :userId and r.deletedAt is null and r.eatenAt >= :from and r.eatenAt < :to
			  and (r.eatenAt < :cursorAt or (r.eatenAt = :cursorAt and r.id < :cursorId))
			order by r.eatenAt desc, r.id desc""")
	List<MealRecord> findPageAfter(Long userId, Instant from, Instant to, Instant cursorAt, Long cursorId, Limit limit);


	@Query("select distinct r.userId from MealRecord r where r.deletedAt is null and r.eatenAt >= :since")
	List<Long> findUserIdsEatenSince(Instant since);

	@Query("select max(r.createdAt) from MealRecord r where r.userId = :userId and r.deletedAt is null")
	Instant findLastCreatedAt(long userId);

}
