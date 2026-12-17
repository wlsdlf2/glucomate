package com.glucomate.user.consent;

import java.util.List;

/**
 * 종류별 최신 동의 상태와 필수 동의 완료 여부.
 */
public record ConsentStatus(boolean requiredCompleted, List<Consent> latest) {

}
