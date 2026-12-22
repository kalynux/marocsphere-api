package ma.marocsphere.modules.reviews.controllers;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.reviews.dto.PlatformReviewDtos;
import ma.marocsphere.modules.reviews.services.PlatformReviewService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in user's review of MarocSphere (3.6): clients, artisans and guides. */
@RestController
@RequestMapping("/api/account/platform-review")
@PreAuthorize("isAuthenticated()")
public class AccountPlatformReviewController {

	private final PlatformReviewService reviews;

	public AccountPlatformReviewController(PlatformReviewService reviews) {
		this.reviews = reviews;
	}

	/** {@code data} is null when the user has not written one. */
	@GetMapping
	public ApiResponse<PlatformReviewDtos.OwnView> get(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(reviews.own(jwt.getSubject()).map(PlatformReviewService::ownView).orElse(null));
	}

	/** 201 the first time, 200 when it replaces the earlier one; either way it waits for an admin again. */
	@PostMapping
	public ResponseEntity<ApiResponse<PlatformReviewDtos.OwnView>> write(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody PlatformReviewDtos.WriteRequest body) {
		PlatformReviewService.Written written = reviews.write(jwt.getSubject(), body);
		return ResponseEntity.status(written.created() ? HttpStatus.CREATED : HttpStatus.OK)
			.body(ApiResponse.ok(PlatformReviewService.ownView(written.review()),
					"Thank you: your review will be shown once it is approved"));
	}

	@DeleteMapping
	public ApiResponse<Void> delete(@AuthenticationPrincipal Jwt jwt) {
		reviews.deleteOwn(jwt.getSubject());
		return ApiResponse.message("Review deleted");
	}
}
