package com.glucomate.common.apidoc;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.glucomate.common.error.ErrorResponse;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

/**
 * API 문서(springdoc) 설정. 문서 노출은 local · dev 프로필에서만 켠다 (application-*.yml).
 */
@Configuration(proxyBeanMethods = false)
class OpenApiConfig {

	@Bean
	OpenAPI glucomateOpenApi() {
		return new OpenAPI().info(new Info()
				.title("글루코메이트 API")
				.version("v1")
				.description("에러는 모두 ErrorResponse 형식이고, 앱은 message가 아니라 code로 분기한다."));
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
