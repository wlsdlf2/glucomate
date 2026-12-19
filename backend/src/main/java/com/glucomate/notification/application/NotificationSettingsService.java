package com.glucomate.notification.application;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.notification.domain.AlarmType;
import com.glucomate.notification.store.NotificationSetting;
import com.glucomate.notification.store.NotificationSettingRepository;

/** 알림 유형별 켜기/끄기 (행이 없으면 켬) */
@Service
@Transactional
public class NotificationSettingsService {

	/** 사용자가 켜고 끌 수 있는 유형 */
	public static final List<AlarmType> TYPES = List.of(AlarmType.MEDICATION, AlarmType.FASTING, AlarmType.POST_MEAL,
			AlarmType.MEAL_CHECK, AlarmType.MISSION);

	private final NotificationSettingRepository settings;

	private final Clock clock;

	NotificationSettingsService(NotificationSettingRepository settings, Clock clock) {
		this.settings = settings;
		this.clock = clock;
	}

	public record Item(AlarmType type, boolean enabled) {
	}

	@Transactional(readOnly = true)
	public List<Item> list(long userId) {
		Map<String, Boolean> saved = settings.findByUserId(userId)
			.stream()
			.collect(Collectors.toMap(NotificationSetting::getType, NotificationSetting::isEnabled));
		return TYPES.stream().map(t -> new Item(t, saved.getOrDefault(t.name(), true))).toList();
	}

	@Transactional(readOnly = true)
	public Set<AlarmType> enabledTypes(long userId) {
		return list(userId).stream().filter(Item::enabled).map(Item::type).collect(Collectors.toSet());
	}

	public List<Item> change(long userId, List<Item> items) {
		var now = clock.instant();
		for (var item : items) {
			settings.findById(new NotificationSetting.Key(userId, item.type().name()))
				.ifPresentOrElse(s -> s.change(item.enabled(), now),
						() -> settings.save(NotificationSetting.of(userId, item.type().name(), item.enabled(), now)));
		}
		return list(userId);
	}

}
