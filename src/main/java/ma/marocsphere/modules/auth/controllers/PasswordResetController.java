package ma.marocsphere.modules.auth.controllers;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.auth.dto.PasswordResetDtos;
import ma.marocsphere.modules.auth.services.PasswordResetService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code /api/auth/password-reset}: open to anyone, who by definition cannot sign in (launch plan P1.3, D-83). */
@RestController
@RequestMapping("/api/auth/password-reset")
public class PasswordResetController {

	private final PasswordResetService resets;

	public PasswordResetController(PasswordResetService resets) {
		this.resets = resets;
	}

	/** The same answer with or without an account. */
	@PostMapping
	public ApiResponse<Void> ask(@Valid @RequestBody PasswordResetDtos.Ask body) {
		resets.ask(body.email());
		return ApiResponse.message("If an account has this email, a link is on its way");
	}

	@PostMapping("/confirm")
	public ApiResponse<Void> confirm(@Valid @RequestBody PasswordResetDtos.Confirm body) {
		resets.choose(body.token(), body.newPassword());
		return ApiResponse.message("Password changed: sign in with the new one");
	}
}
