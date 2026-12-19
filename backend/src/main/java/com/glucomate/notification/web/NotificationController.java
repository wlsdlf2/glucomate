package com.glucomate.notification.web;

import org.springframework.http.HttpStatus;
import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.glucomate.common.security.CurrentUserId;
import com.glucomate.notification.application.DeviceTokenService;
import com.glucomate.notification.application.FrequencyService;
import com.glucomate.notification.application.NotificationDispatcher;
import com.glucomate.notification.application.NotificationSettingsService;
import com.glucomate.notification.domain.AlarmResponse;
import com.glucomate.notification.domain.AlarmType;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** 기기 토큰 · 알림 응답 (API 명세 '대시보드 · 알림') */
@RestController
class NotificationController {

	private final DeviceTokenService devices;

	private final NotificationDispatcher notifications;

	private final NotificationSettingsService settings;

	private final FrequencyService frequency;

	NotificationController(DeviceTokenService devices, NotificationDispatcher notifications,
			NotificationSettingsService settings, FrequencyService frequency) {
		this.devices = devices;
		this.notifications = notifications;
		this.settings = settings;
		this.frequency = frequency;
	}

	@GetMapping("/notification-settings")
	SettingsResponse settings(@CurrentUserId Long userId) {
		return new SettingsResponse(settings.list(userId), frequency.reduced(userId));
	}

	/** 자동으로 줄어든 알림 빈도를 원래대로 */
	@PostMapping("/notification-settings/reset-frequency")
	SettingsResponse resetFrequency(@CurrentUserId Long userId) {
		frequency.reset(userId);
		return settings(userId);
	}

	/** 보낸 유형만 바꾼다 */
	@PatchMapping("/notification-settings")
	SettingsResponse changeSettings(@CurrentUserId Long userId, @Valid @RequestBody SettingsRequest request) {
		settings.change(userId, request.items().stream()
			.map(i -> new NotificationSettingsService.Item(i.type(), i.enabled()))
			.toList());
		return settings(userId);
	}

	@PostMapping("/device-tokens")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void register(@CurrentUserId Long userId, @Valid @RequestBody TokenRequest request) {
		devices.register(userId, request.platform(), request.token());
	}

	/** 토큰은 경로가 아니라 본문으로 받는다 (접근 · 프록시 로그에 남지 않게) */
	@DeleteMapping("/device-tokens")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@CurrentUserId Long userId, @Valid @RequestBody DeleteTokenRequest request) {
		devices.delete(userId, request.token());
	}

	@PostMapping("/notifications/{id}/responses")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void respond(@CurrentUserId Long userId, @PathVariable long id, @Valid @RequestBody ResponseRequest request) {
		notifications.respond(userId, id, request.response());
	}

	/** 토큰은 형식만 서비스에서 본다 (DEVICE_TOKEN_INVALID) */
	record TokenRequest(@NotNull @Pattern(regexp = "ANDROID|IOS") String platform, @NotNull String token) {

		@Override
		public String toString() {
			return "TokenRequest[platform=" + platform + "]";
		}

	}

	record DeleteTokenRequest(@jakarta.validation.constraints.NotBlank String token) {

		@Override
		public String toString() {
			return "DeleteTokenRequest[]";
		}

	}

	record ResponseRequest(@NotNull AlarmResponse response) {
	}

	/** @param reduced 자동으로 줄어든 알림 (앱에서 알리고 되돌릴 수 있게) */
	record SettingsResponse(List<NotificationSettingsService.Item> items, List<FrequencyService.Reduced> reduced) {
	}

	record SettingsRequest(@NotNull List<@Valid @NotNull Item> items) {

		record Item(@NotNull AlarmType type, @NotNull Boolean enabled) {
		}

	}

}
