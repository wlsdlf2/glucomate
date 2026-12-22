package com.glucomate.notification.postmeal;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface PostMealAlarmScheduleRepository extends JpaRepository<PostMealAlarmSchedule, Long> {

	/** 행이 없으면 순번 0(아무 이벤트도 받지 않음)으로 만든다. 이미 있으면 아무것도 하지 않는다 */
	@Modifying
	@Query(value = """
			insert into post_meal_alarm_schedules (meal_record_id, user_id, alarm_at, sequence, updated_at)
			values (:mealRecordId, :userId, null, 0, :now)
			on conflict (meal_record_id) do nothing""", nativeQuery = true)
	void insertIfAbsent(long mealRecordId, long userId, Instant now);

	/** 같은 식사의 이벤트가 동시에 처리돼도 순번 비교가 겹치지 않게 행을 잠근다 (select ... for update) */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select s from PostMealAlarmSchedule s where s.mealRecordId = :mealRecordId")
	Optional<PostMealAlarmSchedule> findForUpdate(long mealRecordId);

	@Query("select s from PostMealAlarmSchedule s where s.userId = :userId and s.alarmAt > :from and s.alarmAt <= :to")
	List<PostMealAlarmSchedule> findDue(long userId, Instant from, Instant to);

}
