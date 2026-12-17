package com.glucomate.auth.account;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.glucomate.auth.domain.SocialProvider;

public interface AuthAccountRepository extends JpaRepository<AuthAccount, Long> {

	Optional<AuthAccount> findByProviderAndProviderUserId(SocialProvider provider, String providerUserId);

}
