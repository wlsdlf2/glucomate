package com.glucomate;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

@DisplayName("모듈 구조")
class ModularityTests {

	static final ApplicationModules modules = ApplicationModules.of(GlucomateApplication.class);

	@Test
	@DisplayName("모듈 사이에 순환 의존이나 다른 모듈 내부 참조가 없다")
	void verifiesModuleBoundaries() {
		modules.verify();
	}

	@Test
	@DisplayName("모듈은 시스템 설계 문서의 9개다")
	void hasModulesFromDesignDoc() {
		assertThat(modules.stream().map(module -> module.getIdentifier().toString()))
			.containsExactlyInAnyOrder("common", "auth", "user", "record", "insight", "mission", "medication",
					"reward", "notification");
	}

	@Test
	@DisplayName("common 모듈은 모든 모듈이 하위 패키지까지 쓸 수 있도록 열려 있다")
	void commonModuleIsOpen() {
		assertThat(module("common").isOpen()).isTrue();
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "auth", "user", "record", "insight", "mission", "medication", "reward", "notification" })
	@DisplayName("도메인 모듈은 닫혀 있어 내부 패키지를 다른 모듈에 숨긴다")
	void domainModulesAreClosed(String name) {
		assertThat(module(name).isOpen()).isFalse();
	}

	@Test
	@DisplayName("모듈 의존 그림(PlantUML)을 만든다")
	void writesModuleDocumentation() {
		new Documenter(modules).writeDocumentation();
	}

	private static ApplicationModule module(String name) {
		return modules.getModuleByName(name).orElseThrow();
	}

}
