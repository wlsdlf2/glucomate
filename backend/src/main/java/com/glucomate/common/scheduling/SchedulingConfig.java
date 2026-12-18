package com.glucomate.common.scheduling;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 주기 작업(@Scheduled). 테스트에서는 glucomate.scheduling.enabled=false로 끄고 작업 메서드를 직접 부른다 (시계를 옮겨 가며
 * 확인하기 위해).
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "glucomate.scheduling.enabled", havingValue = "true")
@EnableScheduling
class SchedulingConfig {

}
