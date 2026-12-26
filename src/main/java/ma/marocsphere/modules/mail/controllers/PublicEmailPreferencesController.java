package ma.marocsphere.modules.mail.controllers;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.mail.dto.EmailPreferencesDtos;
import ma.marocsphere.modules.mail.services.EmailPreferences;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Stops one kind of mail from the link of a mail, without signing in (P1.2, D-78). A POST behind a
 * button, never the link itself: mail programs open links on their own to check them.
 */
@RestController
@RequestMapping("/api/public/email-preferences")
public class PublicEmailPreferencesController {

	private final EmailPreferences preferences;

	public PublicEmailPreferencesController(EmailPreferences preferences) {
		this.preferences = preferences;
	}

	@PostMapping("/stop")
	public ApiResponse<EmailPreferencesDtos.Stopped> stop(@Valid @RequestBody EmailPreferencesDtos.StopRequest body) {
		preferences.stop(body.kind(), body.token());
		return ApiResponse.ok(new EmailPreferencesDtos.Stopped(body.kind()));
	}
}
