package ma.marocsphere.modules.reviews.controllers;

import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.reviews.dto.PlatformReviewDtos;
import ma.marocsphere.modules.reviews.services.PlatformReviewPrompts;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * When the site asks the client to review MarocSphere (P2.7, D-89). The review itself is written
 * through {@link AccountPlatformReviewController}, which partners use too.
 */
@RestController
@RequestMapping("/api/client/platform-review/prompt")
@PreAuthorize("hasRole('CLIENT')")
public class ClientPlatformReviewController {

	private final PlatformReviewPrompts prompts;

	public ClientPlatformReviewController(PlatformReviewPrompts prompts) {
		this.prompts = prompts;
	}

	@GetMapping
	public ApiResponse<PlatformReviewDtos.Prompt> get(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(new PlatformReviewDtos.Prompt(prompts.ask(jwt.getSubject())));
	}

	/** "Later", or the window closed without a review: not asked again for 14 days. */
	@PostMapping("/later")
	public ApiResponse<Void> later(@AuthenticationPrincipal Jwt jwt) {
		prompts.later(jwt.getSubject());
		return ApiResponse.message("Not asked again for now");
	}
}
