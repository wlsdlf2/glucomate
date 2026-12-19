package com.glucomate.notification.store;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, Long> {

	Optional<NotificationLog> findByIdAndUserId(long id, long userId);

}
