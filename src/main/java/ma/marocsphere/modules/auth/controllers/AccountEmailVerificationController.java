package ma.marocsphere.modules.auth.controllers;

import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.auth.dto.EmailVerificationDtos;
import ma.marocsphere.modules.auth.services.EmailVerificationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code /api/account/email-verification}: the signed-in person asks for the link again (launch plan P1.4, D-84). */
@RestController
public class AccountEmailVerificationController {

	private final EmailVerificationService verifications;

	public AccountEmailVerificationController(EmailVerificationService verifications) {
		this.verifications = verifications;
	}

	@PostMapping("/api/account/email-verification")
	public ApiResponse<EmailVerificationDtos.State> sendAgain(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(new EmailVerificationDtos.State(verifications.sendAgain(jwt.getSubject())));
	}
}
