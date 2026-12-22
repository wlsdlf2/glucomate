package com.glucomate.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * 통합 테스트용 PostgreSQL. 로컬 docker-compose · 운영과 같은 메이저 버전으로 고정한다.
 *
 * <p>
 * 설정이 다른 Spring 컨텍스트(MockMvc 유무, 슬라이스 등)마다 컨테이너를 새로 띄우면 전체 테스트에서 컨테이너가 수십 개까지
 * 동시에 떠 Docker Desktop이 멈춘다. 그래서 JVM 하나에 컨테이너 하나를 만들어 모든 컨텍스트가 같이 쓴다. 테스트는 매번 새
 * 사용자를 만들어 쓰므로 DB를 같이 써도 서로 영향이 없고, Flyway는 처음 컨텍스트에서만 실제로 적용된다.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	static final DockerImageName POSTGRES_IMAGE = DockerImageName.parse("postgres:18-alpine")
		.asCompatibleSubstituteFor("postgres");

	/**
	 * 컨텍스트가 닫혀도 멈추지 않는다. destroyMethod를 비워도 Spring Boot의 Testcontainers 처리기가 컨테이너를 따로 멈춰서, 첫
	 * 컨텍스트가 닫힌 뒤 나머지 컨텍스트가 종료 처리(끝나지 않은 이벤트 조회)에서 연결 시간 초과(30초)까지 기다렸다.
	 */
	private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(POSTGRES_IMAGE) {

		@Override
		public void stop() {
			// JVM이 끝나면 Ryuk가 정리한다
		}

	};

	/**
	 * 컨텍스트마다 같은 컨테이너를 돌려준다. start()는 이미 떠 있으면 아무것도 하지 않는다. 컨텍스트 하나가 닫힐 때 다른 컨텍스트가
	 * 쓰는 컨테이너를 멈추지 않도록 Spring의 종료 처리는 끄고({@link #POSTGRES}), JVM이 끝나면 Testcontainers(Ryuk)가
	 * 정리한다.
	 */
	@Bean(destroyMethod = "")
	@ServiceConnection
	PostgreSQLContainer postgresContainer() {
		return POSTGRES;
	}

}
