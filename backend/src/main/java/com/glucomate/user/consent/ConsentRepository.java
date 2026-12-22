package com.glucomate.user.consent;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ConsentRepository extends JpaRepository<Consent, Long> {

	List<Consent> findByUserIdOrderByIdAsc(Long userId);

	Optional<Consent> findFirstByUserIdAndTypeOrderByIdDesc(Long userId, ConsentType type);

}
