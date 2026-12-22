package com.glucomate.user.web;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.glucomate.common.security.CurrentUserId;
import com.glucomate.user.UserService;
import com.glucomate.user.consent.ConsentItem;
import com.glucomate.user.consent.ConsentNotRequired;
import com.glucomate.user.consent.ConsentService;
import com.glucomate.user.consent.ConsentStatus;
import com.glucomate.user.consent.ConsentType;
import com.glucomate.user.profile.ProfileChange;
import com.glucomate.user.profile.RoutineChange;
import com.glucomate.user.profile.ProfileService;
import com.glucomate.user.profile.ProfileSettings;
import com.glucomate.user.profile.TargetRange;
import com.glucomate.user.withdrawal.WithdrawalService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
class UserController {

	private final UserService userService;

	private final ConsentService consentService;

	private final ProfileService profileService;

	private final WithdrawalService withdrawalService;

	UserController(UserService userService, ConsentService consentService, ProfileService profileService,
			WithdrawalService withdrawalService) {
		this.userService = userService;
		this.consentService = consentService;
		this.profileService = profileService;
		this.withdrawalService = withdrawalService;
	}

	@GetMapping("/users/me")
	MeResponse me(@CurrentUserId Long userId) {
		return meOf(userId, profileService.get(userId));
	}

	@PatchMapping("/users/me/profile")
	MeResponse updateProfile(@CurrentUserId Long userId, @RequestBody ProfileRequest request) {
		var change = new ProfileChange(request.timezone(), request.fastingTarget(), request.postMealTarget(),
				request.postMealAlarmMinutes(), request.theme());
		var routine = new RoutineChange(request.wakeTime(), request.fastingTime(), request.breakfastTime(),
				request.lunchTime(), request.dinnerTime(), request.bedTime(), request.alarmMeals(),
				request.measureFrequency(), request.diabetesType(), request.primaryMeasure(), request.usesMedication(),
				request.skippedMeals());
		return meOf(userId, profileService.update(userId, change, routine));
	}

	/** 남은 온보딩(기본 정보 · 생활 시간 · 알림 · 테마)을 마침. 다시 보내도 그대로 */
	@PostMapping("/users/me/onboarding")
	MeResponse completeOnboarding(@CurrentUserId Long userId) {
		userService.completeOnboarding(userId);
		return meOf(userId, profileService.get(userId));
	}

	private MeResponse meOf(long userId, ProfileSettings profile) {
		var user = userService.getUser(userId);
		var r = profileService.routine(userId);
		return new MeResponse(user.id(), user.status(), profileService.onboardingCompleted(userId),
				new ProfileView(profile.timezone().getId(), profile.fastingTarget(), profile.postMealTarget(),
						profile.postMealAlarmMinutes(), profile.theme().name(), r.wake(), r.fasting(), r.breakfast(),
						r.lunch(), r.dinner(), r.bed(), r.alarmMeals(), r.measureFrequency(), r.diabetesType(),
						r.primaryMeasure(), r.usesMedication()));
	}

	/** 탈퇴: 모든 데이터를 바로 지운다. 되돌릴 수 없다 */
	@ConsentNotRequired
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@DeleteMapping("/users/me")
	void withdraw(@CurrentUserId Long userId) {
		withdrawalService.withdraw(userId);
	}

	@ConsentNotRequired
	@GetMapping("/users/me/consents")
	ConsentStatusResponse consents(@CurrentUserId Long userId) {
		return ConsentStatusResponse.of(consentService.status(userId));
	}

	@ConsentNotRequired
	@PostMapping("/users/me/consents")
	ConsentStatusResponse saveConsents(@CurrentUserId Long userId, @Valid @RequestBody ConsentRequest request) {
		var items = request.consents().stream()
				.map(item -> new ConsentItem(item.type(), item.version(), item.agreed()))
				.toList();
		return ConsentStatusResponse.of(consentService.save(userId, items));
	}

	/** @param onboardingCompleted false면 앱이 남은 온보딩으로 보낸다 */
	record MeResponse(long id, String status, boolean onboardingCompleted, ProfileView profile) {
	}

	/** 생활 시간 · 알림 대상 끼니 · 측정 빈도는 알림 예정 시각의 기준 (docs/phase4-issues.md 41번) */
	record ProfileView(String timezone, TargetRange fastingTarget, TargetRange postMealTarget,
			int postMealAlarmMinutes, String theme, LocalTime wakeTime, LocalTime fastingTime, LocalTime breakfastTime,
			LocalTime lunchTime, LocalTime dinnerTime, LocalTime bedTime, List<String> alarmMeals,
			String measureFrequency, String diabetesType, String primaryMeasure, Boolean usesMedication) {
	}

	/** 보내지 않은 항목(null)은 바꾸지 않는다. 안 먹는 끼니는 skippedMeals로 (끼니 시각 null은 '바꾸지 않음'). 목표 범위는 최소 · 최대를 함께 보낸다 */
	record ProfileRequest(String timezone, TargetRange fastingTarget, TargetRange postMealTarget,
			Integer postMealAlarmMinutes, String theme, LocalTime wakeTime, LocalTime fastingTime,
			LocalTime breakfastTime, LocalTime lunchTime, LocalTime dinnerTime, LocalTime bedTime,
			List<String> alarmMeals, String measureFrequency, String diabetesType, String primaryMeasure,
			Boolean usesMedication, List<String> skippedMeals) {
	}

	record ConsentRequest(@NotEmpty List<@Valid @NotNull Item> consents) {

		record Item(@NotNull ConsentType type, @NotBlank @Size(max = 30) String version, @NotNull Boolean agreed) {
		}

	}

	/** @param pending (다시) 동의해야 하는 필수 항목 */
	record ConsentStatusResponse(boolean requiredCompleted, List<ConsentType> pending, List<ConsentView> consents) {

		static ConsentStatusResponse of(ConsentStatus status) {
			return new ConsentStatusResponse(status.requiredCompleted(), status.pending(), status.latest().stream()
					.map(c -> new ConsentView(c.getType(), c.getVersion(), c.isAgreed(), c.getAgreedAt(),
							c.getRevokedAt()))
					.toList());
		}

	}

	record ConsentView(ConsentType type, String version, boolean agreed, Instant agreedAt, Instant revokedAt) {
	}

}
