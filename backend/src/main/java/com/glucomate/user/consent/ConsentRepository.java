package com.glucomate.user.consent;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ConsentRepository extends JpaRepository<Consent, Long> {

	List<Consent> findByUserIdOrderByIdAsc(Long userId);

	Optional<Consent> findFirstByUserIdAndTypeOrderByIdDesc(Long userId, ConsentType type);

	/** 한 번이라도 동의한 적 있는 종류 */
	@Query("select distinct c.type from Consent c where c.userId = :userId and c.agreed = true")
	Set<ConsentType> findAgreedTypes(Long userId);

}
