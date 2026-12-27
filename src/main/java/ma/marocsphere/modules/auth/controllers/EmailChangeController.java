package ma.marocsphere.modules.auth.controllers;

import jakarta.validation.Valid;

import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.auth.dto.EmailChangeDtos;
import ma.marocsphere.modules.auth.services.EmailChangeService;
import ma.marocsphere.modules.users.dto.AccountResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** {@code /api/account/email}: a signed-in person changes the address of their account (launch plan P1.5, D-86). */
@RestController
@PreAuthorize("isAuthenticated()")
public class EmailChangeController {

	private final EmailChangeService changes;

	public EmailChangeController(EmailChangeService changes) {
		this.changes = changes;
	}

	@PostMapping("/api/account/email")
	public ApiResponse<EmailChangeDtos.Waiting> ask(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody EmailChangeDtos.Ask body) {
		return ApiResponse.ok(changes.ask(jwt.getSubject(), body.newEmail(), body.currentPassword()));
	}

	@GetMapping("/api/account/email/change")
	public ApiResponse<EmailChangeDtos.Waiting> waiting(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(changes.waiting(jwt.getSubject()));
	}

	@DeleteMapping("/api/account/email/change")
	public ApiResponse<Void> cancel(@AuthenticationPrincipal Jwt jwt) {
		changes.cancel(jwt.getSubject());
		return ApiResponse.message("Change cancelled");
	}

	/** Signed in to the account that asked: the link alone gives nothing to whoever receives it by mistake. */
	@PostMapping("/api/account/email/confirm")
	public ApiResponse<AccountResponse> confirm(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody EmailChangeDtos.Confirm body) {
		return ApiResponse.ok(changes.confirm(jwt.getSubject(), body.token()));
	}
}
