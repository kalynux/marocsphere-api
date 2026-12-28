package ma.marocsphere.modules.guides.controllers;

import jakarta.validation.Valid;
import ma.marocsphere.core.common.VisitPoint;
import ma.marocsphere.core.common.VisitPointRequest;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.guides.dto.GuideDtos;
import ma.marocsphere.modules.guides.dto.GuideDtos.GuideResponse;
import ma.marocsphere.modules.guides.models.PrivateTour;
import ma.marocsphere.modules.guides.services.GuideService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code /api/guide}: the signed-in guide's own profile (inventory #76, #81) and private tour (ADR-002). */
@RestController
@RequestMapping("/api/guide")
@PreAuthorize("hasRole('GUIDE')")
public class GuideController {

	private final GuideService guides;

	public GuideController(GuideService guides) {
		this.guides = guides;
	}

	@GetMapping("/me")
	public ApiResponse<GuideResponse> me(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(guides.view(guides.requireOwn(jwt.getSubject())));
	}

	/** Replaces the profile fields. Names and phone: {@code PUT /api/account/me}. */
	@PutMapping("/me")
	public ApiResponse<GuideResponse> update(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody GuideDtos.Profile body) {
		return ApiResponse.ok(guides.updateOwn(jwt.getSubject(), body));
	}

	@GetMapping("/private-tour")
	public ApiResponse<PrivateTour> privateTour(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(guides.requireOwn(jwt.getSubject()).getPrivateTour());
	}

	@PutMapping("/private-tour")
	public ApiResponse<PrivateTour> updatePrivateTour(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody GuideDtos.PrivateTourRequest body) {
		return ApiResponse.ok(guides.updatePrivateTour(jwt.getSubject(), body));
	}

	/** Replaces the point where travellers may come. Shown to them only with {@code shown: true}. */
	@PutMapping("/visit-point")
	public ApiResponse<VisitPoint> updateVisitPoint(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody VisitPointRequest body) {
		return ApiResponse.ok(guides.updateVisitPoint(jwt.getSubject(), body));
	}

	@DeleteMapping("/visit-point")
	public ApiResponse<Void> removeVisitPoint(@AuthenticationPrincipal Jwt jwt) {
		guides.updateVisitPoint(jwt.getSubject(), null);
		return ApiResponse.message("Point removed");
	}
}
