package com.glucomate;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.event.TransactionalEventListener;

import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

/** 커밋 뒤 처리하는 이벤트는 event_publication에 저장되고, 탈퇴는 맨 바깥 userId로 찾아 지운다 (WithdrawalService) */
@DisplayName("저장되는 이벤트")
class EventUserIdTest {

	@Test
	@DisplayName("커밋 뒤 처리하는 이벤트에는 모두 long userId가 있다 (탈퇴 때 지울 수 있게)")
	void everyPersistedEventHasUserId() {
		var events = new ClassFileImporter().withImportOption(new ImportOption.DoNotIncludeTests())
			.importPackages("com.glucomate")
			.stream()
			.flatMap(type -> type.getMethods().stream())
			.filter(method -> method.isMetaAnnotatedWith(TransactionalEventListener.class)
					|| method.isAnnotatedWith(TransactionalEventListener.class))
			.map(JavaMethod::reflect)
			.map(method -> method.getParameterTypes()[0])
			.distinct()
			.toList();

		assertThat(events).isNotEmpty().allSatisfy(event -> {
			assertThat(event.isRecord()).as(event.getName()).isTrue();
			assertThat(Arrays.stream(event.getRecordComponents())
				.filter(component -> component.getName().equals("userId") && component.getType() == long.class))
				.as(event.getName())
				.hasSize(1);
		});
	}

}
