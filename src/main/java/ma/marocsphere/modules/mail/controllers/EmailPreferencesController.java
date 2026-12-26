package ma.marocsphere.modules.mail.controllers;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.mail.dto.EmailPreferencesDtos;
import ma.marocsphere.modules.mail.services.EmailPreferences;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in person's switches for the mails, whatever their role (P1.2, D-78). */
@RestController
@RequestMapping("/api/account/email-preferences")
@PreAuthorize("isAuthenticated()")
public class EmailPreferencesController {

	private final EmailPreferences preferences;

	public EmailPreferencesController(EmailPreferences preferences) {
		this.preferences = preferences;
	}

	@GetMapping
	public ApiResponse<EmailPreferencesDtos.View> read(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(preferences.of(jwt.getSubject()));
	}

	@PutMapping
	public ApiResponse<EmailPreferencesDtos.View> replace(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody EmailPreferencesDtos.Request body) {
		return ApiResponse.ok(preferences.replace(jwt.getSubject(), body));
	}
}
