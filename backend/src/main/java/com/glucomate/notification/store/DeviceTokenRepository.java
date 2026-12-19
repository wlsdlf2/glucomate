package com.glucomate.notification.store;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface DeviceTokenRepository extends JpaRepository<DeviceToken, Long> {

	Optional<DeviceToken> findByToken(String token);

	List<DeviceToken> findByUserId(long userId);

	@Modifying
	@Query("delete from DeviceToken d where d.token = :token")
	int deleteByToken(String token);

	@Query("select distinct d.userId from DeviceToken d")
	List<Long> findUserIds();

}
