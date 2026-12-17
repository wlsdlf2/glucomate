package com.glucomate.user.web;

import java.time.Instant;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.glucomate.common.security.CurrentUserId;
import com.glucomate.user.UserService;
import com.glucomate.user.consent.ConsentItem;
import com.glucomate.user.consent.ConsentService;
import com.glucomate.user.consent.ConsentStatus;
import com.glucomate.user.consent.ConsentType;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
class UserController {

	private final UserService userService;

	private final ConsentService consentService;

	UserController(UserService userService, ConsentService consentService) {
		this.userService = userService;
		this.consentService = consentService;
	}

	@GetMapping("/users/me")
	MeResponse me(@CurrentUserId Long userId) {
		var user = userService.getUser(userId);
		return new MeResponse(user.id(), user.status());
	}

	@GetMapping("/users/me/consents")
	ConsentStatusResponse consents(@CurrentUserId Long userId) {
		return ConsentStatusResponse.of(consentService.status(userId));
	}

	@PostMapping("/users/me/consents")
	ConsentStatusResponse saveConsents(@CurrentUserId Long userId, @Valid @RequestBody ConsentRequest request) {
		var items = request.consents().stream()
				.map(item -> new ConsentItem(item.type(), item.version(), item.agreed()))
				.toList();
		return ConsentStatusResponse.of(consentService.save(userId, items));
	}

	record MeResponse(long id, String status) {
	}

	record ConsentRequest(@NotEmpty List<@Valid @NotNull Item> consents) {

		record Item(@NotNull ConsentType type, @NotBlank @Size(max = 30) String version, @NotNull Boolean agreed) {
		}

	}

	record ConsentStatusResponse(boolean requiredCompleted, List<ConsentView> consents) {

		static ConsentStatusResponse of(ConsentStatus status) {
			return new ConsentStatusResponse(status.requiredCompleted(), status.latest().stream()
					.map(c -> new ConsentView(c.getType(), c.getVersion(), c.isAgreed(), c.getAgreedAt(),
							c.getRevokedAt()))
					.toList());
		}

	}

	record ConsentView(ConsentType type, String version, boolean agreed, Instant agreedAt, Instant revokedAt) {
	}

}
