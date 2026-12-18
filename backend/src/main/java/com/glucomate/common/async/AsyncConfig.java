package com.glucomate.common.async;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * 모듈 간 이벤트 리스너(@ApplicationModuleListener)를 발행한 요청이 커밋된 뒤 별도 스레드에서 처리한다. 실행기는 Spring
 * Boot가 만드는 applicationTaskExecutor.
 */
@Configuration(proxyBeanMethods = false)
@EnableAsync
class AsyncConfig {

}
