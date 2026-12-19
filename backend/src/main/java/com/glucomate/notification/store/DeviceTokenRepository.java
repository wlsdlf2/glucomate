package com.glucomate.notification.store;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface DeviceTokenRepository extends JpaRepository<DeviceToken, Long> {

	Optional<DeviceToken> findByToken(String token);

	/** 같은 토큰이면 주인 · 플랫폼 · 시각을 바꾼다 (동시 등록에도 UNIQUE 위반 없이) */
	@Modifying
	@Query(nativeQuery = true, value = """
			insert into device_tokens (user_id, platform, token, last_seen_at, created_at)
			values (:userId, :platform, :token, :now, :now)
			on conflict (token) do update
			  set user_id = excluded.user_id, platform = excluded.platform, last_seen_at = excluded.last_seen_at""")
	void upsert(long userId, String platform, String token, java.time.Instant now);

	List<DeviceToken> findByUserId(long userId);

	@Modifying
	@Query("delete from DeviceToken d where d.token = :token")
	int deleteByToken(String token);

	@Query("select distinct d.userId from DeviceToken d")
	List<Long> findUserIds();

}
