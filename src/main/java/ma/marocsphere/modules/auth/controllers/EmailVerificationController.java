package ma.marocsphere.modules.auth.controllers;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.auth.dto.EmailVerificationDtos;
import ma.marocsphere.modules.auth.services.EmailVerificationService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** {@code /api/auth/email-verification}: open to anyone, the mail may be read on another device (launch plan P1.4, D-84). */
@RestController
public class EmailVerificationController {

	private final EmailVerificationService verifications;

	public EmailVerificationController(EmailVerificationService verifications) {
		this.verifications = verifications;
	}

	@PostMapping("/api/auth/email-verification/confirm")
	public ApiResponse<Void> confirm(@Valid @RequestBody EmailVerificationDtos.Confirm body) {
		verifications.confirm(body.token());
		return ApiResponse.message("Email confirmed");
	}
}
