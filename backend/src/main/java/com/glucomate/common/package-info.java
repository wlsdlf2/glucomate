/**
 * 공통 설정 · 예외 · 시간(Clock). 도메인 규칙을 두지 않는다.
 * <p>
 * 모든 모듈이 하위 패키지(예: common.error)까지 쓰도록 OPEN 모듈로 둔다.
 * 그래서 경계 검증이 느슨하므로, 특정 도메인에 속하는 코드는 여기에 넣지 않는다.
 */
@ApplicationModule(displayName = "공통", type = ApplicationModule.Type.OPEN)
package com.glucomate.common;

import org.springframework.modulith.ApplicationModule;
