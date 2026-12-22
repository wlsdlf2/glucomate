package com.glucomate.user.consent;

import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param requiredVersions 항목마다 지금 유효한 가장 이른 약관 버전(날짜). 올리면 그 전에 동의한 사용자에게 다시 동의를 받는다 */
@ConfigurationProperties("glucomate.consent")
record ConsentProperties(Map<ConsentType, String> requiredVersions) {

}
