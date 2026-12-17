package com.glucomate;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.util.ClassUtils;
import org.springframework.web.bind.annotation.RestController;

import com.glucomate.support.IntegrationTest;

/**
 * 컨텍스트가 뜬다는 것 자체가 JPA ddl-auto=validate(엔티티 ↔ 테이블 일치) 통과를 뜻한다.
 */
@IntegrationTest
@DisplayName("애플리케이션 기동")
class ApplicationStartupTest {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	Flyway flyway;

	@Autowired
	ApplicationContext context;

	@Test
	@DisplayName("테스트 DB는 운영과 같은 PostgreSQL 18이다")
	void testDatabaseIsPostgres18() {
		Integer versionNum = jdbcTemplate.queryForObject("SHOW server_version_num", Integer.class);

		assertThat(versionNum).isBetween(180000, 189999);
	}

	@Test
	@DisplayName("기동하면 Flyway 마이그레이션이 남김없이 적용된다")
	void allMigrationsApplied() {
		var info = flyway.info();

		assertThat(info.applied()).isNotEmpty();
		assertThat(info.pending()).isEmpty();
	}

	@Test
	@DisplayName("전체 앱에는 슬라이스 테스트의 테스트 전용 컨트롤러가 섞이지 않는다")
	void noTestControllersInFullContext() {
		var testControllers = context.getBeansWithAnnotation(RestController.class).values().stream()
				.map(bean -> ClassUtils.getUserClass(bean).getName())
				.filter(name -> name.contains("Test$"))
				.toList();

		assertThat(testControllers).isEmpty();
	}

}
