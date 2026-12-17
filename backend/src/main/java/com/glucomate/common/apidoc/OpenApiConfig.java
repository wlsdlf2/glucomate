package com.glucomate.common.apidoc;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

import com.glucomate.common.error.ErrorResponse;
import com.glucomate.common.security.TokenEndpoints;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * API 문서(springdoc) 설정. 문서 노출은 local · dev 프로필에서만 켠다 (application-*.yml).
 */
@Configuration(proxyBeanMethods = false)
class OpenApiConfig {

	private static final String BEARER = "bearerAuth";

	@Bean
	OpenAPI glucomateOpenApi() {
		return new OpenAPI().info(new Info()
				.title("글루코메이트 API")
				.version("v1")
				.description("에러는 모두 ErrorResponse 형식이고, 앱은 message가 아니라 code로 분기한다."));
	}

	/**
	 * Swagger UI에서 Access 토큰을 넣을 수 있게 Bearer 스킴을 두고,
	 * 토큰 발급 경로(로그인 · 갱신)를 뺀 API에 토큰이 필요하다고 표시한다.
	 */
	@Bean
	OpenApiCustomizer bearerSecurity() {
		return openApi -> {
			if (openApi.getComponents() == null) {
				openApi.setComponents(new Components());
			}
			openApi.getComponents().addSecuritySchemes(BEARER, new SecurityScheme()
					.type(SecurityScheme.Type.HTTP)
					.scheme("bearer")
					.bearerFormat("JWT"));
			if (openApi.getPaths() == null) {
				return;
			}
			openApi.getPaths().forEach((path, item) -> item.readOperationsMap().forEach((method, operation) -> {
				if (!TokenEndpoints.contains(HttpMethod.valueOf(method.name()), path)) {
					operation.addSecurityItem(new SecurityRequirement().addList(BEARER));
				}
			}));
		};
	}

	// 공통 에러 응답 스키마를 문서에 넣는다. 엔드포인트가 직접 참조하지 않아도 보이게
	@Bean
	OpenApiCustomizer errorResponseSchema() {
		return openApi -> {
			if (openApi.getComponents() == null) {
				openApi.setComponents(new Components());
			}
			var components = openApi.getComponents();
			var resolved = ModelConverters.getInstance().readAllAsResolvedSchema(ErrorResponse.class);
			resolved.referencedSchemas.forEach(components::addSchemas);
			components.addSchemas("ErrorResponse", resolved.schema);
		};
	}
}
