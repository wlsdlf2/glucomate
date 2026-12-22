package com.glucomate.user.consent;

import java.util.List;

/**
 * 종류별 최신 동의 상태.
 * @param pending (다시) 동의해야 하는 필수 항목. 비어 있으면 필수 동의 완료
 */
public record ConsentStatus(List<ConsentType> pending, List<Consent> latest) {

	public boolean requiredCompleted() {
		return pending.isEmpty();
	}

}
