package com.glucomate;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.core.Violations;

import com.tngtech.archunit.core.importer.ImportOption;

/**
 * ModularityTests가 실제로 위반을 잡는지, 일부러 규칙을 어긴 가짜 모듈(testfixture)로 확인한다.
 */
@DisplayName("모듈 경계 검증은")
class ModuleBoundaryVerificationTest {

	// 가짜 모듈은 test 소스에 있으므로, 기본값(테스트 클래스 제외) 대신 모두 포함해 읽는다
	static final ImportOption INCLUDE_TEST_CLASSES = location -> true;

	static final String FIXTURES = "com.glucomate.testfixture.";

	@Test
	@DisplayName("다른 모듈의 공개 서비스만 쓰면 통과한다")
	void passesWhenUsingPublicService() {
		var modules = modulesIn("publicaccess");

		assertThatCode(modules::verify).doesNotThrowAnyException();
	}

	@Test
	@DisplayName("다른 모듈의 내부 패키지(리포지토리)를 쓰면 실패한다")
	void failsWhenUsingAnotherModulesInternals() {
		var modules = modulesIn("internalaccess");

		assertThatThrownBy(modules::verify).isInstanceOf(Violations.class)
			.hasMessageContaining("non-exposed type")
			.hasMessageContaining("GlucoseRepository");
	}

	@Test
	@DisplayName("두 모듈이 서로를 참조하면(순환 의존) 실패한다")
	void failsOnCyclicDependency() {
		var modules = modulesIn("cycle");

		assertThatThrownBy(modules::verify).isInstanceOf(Violations.class)
			.hasMessageContaining("Cycle detected");
	}

	private static ApplicationModules modulesIn(String fixture) {
		return ApplicationModules.of(FIXTURES + fixture, INCLUDE_TEST_CLASSES);
	}

}
