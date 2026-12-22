package com.glucomate.notification.store;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationFrequencyRepository
		extends JpaRepository<NotificationFrequency, NotificationFrequency.Key> {

	List<NotificationFrequency> findByUserIdOrderByAlarmKey(long userId);

}
