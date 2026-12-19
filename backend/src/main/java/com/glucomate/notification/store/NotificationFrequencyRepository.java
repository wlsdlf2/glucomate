package com.glucomate.notification.store;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface NotificationFrequencyRepository
		extends JpaRepository<NotificationFrequency, NotificationFrequency.Key> {

	List<NotificationFrequency> findByUserIdOrderByAlarmKey(long userId);

	@Modifying
	@Query("delete from NotificationFrequency f where f.userId = :userId")
	int deleteByUserId(long userId);

}
