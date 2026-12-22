package com.glucomate.notification.store;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationSettingRepository
		extends JpaRepository<NotificationSetting, NotificationSetting.Key> {

	List<NotificationSetting> findByUserId(long userId);

}
