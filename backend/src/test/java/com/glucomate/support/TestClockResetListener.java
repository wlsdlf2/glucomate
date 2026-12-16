package com.glucomate.support;

import org.springframework.test.context.TestContext;
import org.springframework.test.context.TestExecutionListener;

/**
 * 컨텍스트가 캐시돼 TestClock 빈이 여러 테스트에 공유되므로, 테스트마다 기본 시각으로 되돌린다.
 */
class TestClockResetListener implements TestExecutionListener {

	@Override
	public void beforeTestMethod(TestContext testContext) {
		testContext.getApplicationContext().getBeanProvider(TestClock.class).ifAvailable(TestClock::reset);
	}

}
