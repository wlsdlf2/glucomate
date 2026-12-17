package com.glucomate.auth.token;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

	Optional<RefreshToken> findByTokenHash(String tokenHash);

	/**
	 * 아직 쓰지 않은 토큰만 사용 처리한다. 0이면 동시에 들어온 다른 요청이 먼저 썼다는 뜻.
	 */
	@Modifying(clearAutomatically = true)
	@Query("update RefreshToken t set t.usedAt = :now where t.id = :id and t.usedAt is null")
	int markUsed(Long id, Instant now);

	@Modifying(clearAutomatically = true)
	@Query("update RefreshToken t set t.revokedAt = :now where t.userId = :userId and t.revokedAt is null")
	int revokeAllOfUser(Long userId, Instant now);

	@Modifying(clearAutomatically = true)
	@Query("update RefreshToken t set t.revokedAt = :now "
			+ "where t.tokenHash = :tokenHash and t.userId = :userId and t.revokedAt is null")
	int revoke(String tokenHash, Long userId, Instant now);

}
