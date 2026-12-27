package ma.marocsphere.modules.auth.controllers;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.auth.dto.EmailVerificationDtos;
import ma.marocsphere.modules.auth.services.EmailVerificationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** The confirmation of an address (launch plan P1.4, D-84). */
@RestController
public class EmailVerificationController {

	private final EmailVerificationService verifications;

	public EmailVerificationController(EmailVerificationService verifications) {
		this.verifications = verifications;
	}

	/** Open to anyone: the mail may be read on a device that is not signed in. */
	@PostMapping("/api/auth/email-verification/confirm")
	public ApiResponse<Void> confirm(@Valid @RequestBody EmailVerificationDtos.Confirm body) {
		verifications.confirm(body.token());
		return ApiResponse.message("Email confirmed");
	}

	/** Sends the signed-in person a new link. */
	@PostMapping("/api/account/email-verification")
	public ApiResponse<EmailVerificationDtos.Sent> sendAgain(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(new EmailVerificationDtos.Sent(verifications.sendAgain(jwt.getSubject())));
	}
}
