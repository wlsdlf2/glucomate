package com.glucomate.notification.store;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, Long> {

	Optional<NotificationLog> findByIdAndUserId(long id, long userId);

	/** [from, to)에 남긴 알림 키 (보냄 · 상한으로 건너뜀) */
	@Query("select l.dedupKey from NotificationLog l where l.userId = :userId and l.dedupKey is not null "
			+ "and l.createdAt >= :from and l.createdAt < :to")
	List<String> findKeys(long userId, Instant from, Instant to);

	/** [from, to)에 보낸 알림 수 (복약 제외, 하루 상한에 셈) */
	@Query("select count(l) from NotificationLog l where l.userId = :userId and l.status = 'SENT' "
			+ "and l.type <> 'MEDICATION' and l.sentAt >= :from and l.sentAt < :to")
	long countSent(long userId, Instant from, Instant to);

	Optional<NotificationLog> findByUserIdAndDedupKey(long userId, String dedupKey);

	/** since 뒤에 보낸 그 유형 알림, 최근 것부터 (연속 무응답 세기) */
	@Query("select l from NotificationLog l where l.userId = :userId and l.type = :type and l.status = 'SENT' "
			+ "and l.sentAt > :since order by l.sentAt desc")
	List<NotificationLog> findRecentSent(long userId, String type, Instant since, Limit limit);

	/** since 뒤에 보낸 그 끼니의 그 유형 알림, 최근 것부터 */
	@Query("select l from NotificationLog l where l.userId = :userId and l.type = :type and l.mealType = :mealType "
			+ "and l.status = 'SENT' and l.sentAt > :since order by l.sentAt desc")
	List<NotificationLog> findRecentSentForMeal(long userId, String type, String mealType, Instant since, Limit limit);

}
