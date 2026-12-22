import java.time.Duration
import java.util.concurrent.TimeUnit

plugins {
	java
	jacoco
	id("org.springframework.boot") version "4.2.0"
	id("io.spring.dependency-management") version "1.1.7"
}

group = "com.glucomate"
version = "0.0.1-SNAPSHOT"

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(21)
	}
}

repositories {
	mavenCentral()
}

// Boot BOM이 관리하지 않는 라이브러리 버전. 바꿀 때는 docs/decisions.md에 기록한다.
extra["springModulithVersion"] = "2.2.0"
extra["springAiVersion"] = "2.1.0"
extra["springdocVersion"] = "3.3.0"

dependencies {
	implementation("org.springframework.boot:spring-boot-starter-webmvc")
	implementation("org.springframework.boot:spring-boot-starter-validation")
	implementation("org.springframework.boot:spring-boot-starter-data-jpa")
	implementation("org.springframework.boot:spring-boot-starter-flyway")
	implementation("org.springframework.boot:spring-boot-starter-actuator")
	implementation("org.springframework.boot:spring-boot-starter-security")
	implementation("org.springframework.boot:spring-boot-starter-oauth2-resource-server")
	implementation("org.flywaydb:flyway-database-postgresql")
	implementation("org.springframework.modulith:spring-modulith-starter-core")
	implementation("org.springframework.modulith:spring-modulith-starter-jpa")
	implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:${property("springdocVersion")}")
	// 실험 제목 다듬기 (docs/phase4-issues.md 36번). 공급자는 OpenAI 호환 API, 키가 없으면 spring.ai.model.chat=none으로 끔
	implementation("org.springframework.ai:spring-ai-starter-model-openai")
	runtimeOnly("org.postgresql:postgresql")

	testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
	testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
	testImplementation("org.springframework.boot:spring-boot-starter-security-test")
	testImplementation("org.springframework.boot:spring-boot-testcontainers")
	testImplementation("org.springframework.modulith:spring-modulith-starter-test")
	testImplementation("org.springframework.modulith:spring-modulith-docs")
	testImplementation("org.testcontainers:testcontainers-junit-jupiter")
	testImplementation("org.testcontainers:testcontainers-postgresql")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

dependencyManagement {
	imports {
		mavenBom("org.springframework.modulith:spring-modulith-bom:${property("springModulithVersion")}")
		mavenBom("org.springframework.ai:spring-ai-bom:${property("springAiVersion")}")
	}
}

// 버전이 바뀌어도 Dockerfile이 찾게 이름을 고정한다
tasks.bootJar {
	archiveFileName = "app.jar"
}

tasks.withType<Test> {
	useJUnitPlatform()
}

// Testcontainers가 쓰는 Docker가 멈춰 있으면 테스트가 응답 없이 몇 분씩 매달린다 (로컬 Windows Docker Desktop, docs/decisions.md).
// 테스트 시작 전에 15초 안에 응답하는지 확인하고, 응답이 없으면 바로 실패한다.
// Docker가 필요 없는 순수 도메인 테스트만 돌릴 때는 -PskipDockerCheck로 끈다.
val skipDockerCheck = providers.gradleProperty("skipDockerCheck").isPresent

// 커버리지는 숫자 목표 없이 리포트만 만든다 (docs/notion 9번 테스트 전략)
tasks.test {
	finalizedBy(tasks.jacocoTestReport)
	doFirst {
		if (!skipDockerCheck) {
			requireDockerResponds(Duration.ofSeconds(15))
		}
	}
}

fun requireDockerResponds(timeout: Duration) {
	val hint = "Docker Desktop을 재시작(종료 → wsl --shutdown → 시작)한 뒤 다시 실행하세요. " +
		"Docker가 필요 없는 테스트만 돌리려면 -PskipDockerCheck"
	val process = try {
		ProcessBuilder("docker", "version", "--format", "{{.Server.Version}}")
			.redirectOutput(ProcessBuilder.Redirect.DISCARD)
			.redirectError(ProcessBuilder.Redirect.DISCARD)
			.start()
	} catch (e: java.io.IOException) {
		throw GradleException("docker 명령을 실행할 수 없습니다. Docker가 설치 · 실행 중인지 확인하세요. $hint", e)
	}
	if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
		process.destroyForcibly()
		throw GradleException("Docker가 ${timeout.seconds}초 안에 응답하지 않습니다. $hint")
	}
	if (process.exitValue() != 0) {
		throw GradleException("Docker 엔진에 연결할 수 없습니다 (docker version 종료 코드 ${process.exitValue()}). $hint")
	}
}

tasks.jacocoTestReport {
	dependsOn(tasks.test)
	reports {
		xml.required = true
		html.required = true
	}
	classDirectories.setFrom(classDirectories.files.map {
		fileTree(it) { exclude("com/glucomate/GlucomateApplication.class") }
	})
}

// 로컬 실행 시 레포 루트의 .env(커밋 제외)를 환경 변수로 넘긴다
tasks.named<org.springframework.boot.gradle.tasks.run.BootRun>("bootRun") {
	val envFile = rootProject.file("../.env")
	if (envFile.exists()) {
		envFile.readLines()
			.map { it.trim() }
			.filter { it.isNotEmpty() && !it.startsWith("#") && it.contains("=") }
			.forEach { environment(it.substringBefore("=").trim(), it.substringAfter("=").trim()) }
	}
}
