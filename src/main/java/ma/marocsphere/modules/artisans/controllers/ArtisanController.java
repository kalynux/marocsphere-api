package ma.marocsphere.modules.artisans.controllers;

import jakarta.validation.Valid;
import ma.marocsphere.core.common.VisitPoint;
import ma.marocsphere.core.common.VisitPointRequest;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.artisans.dto.ArtisanProfileRequest;
import ma.marocsphere.modules.artisans.dto.ArtisanResponse;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code /api/artisan}: the signed-in artisan's own profile (inventory #18, #21). */
@RestController
@RequestMapping("/api/artisan")
@PreAuthorize("hasRole('ARTISAN')")
public class ArtisanController {

	private final ArtisanService artisans;

	public ArtisanController(ArtisanService artisans) {
		this.artisans = artisans;
	}

	@GetMapping("/me")
	public ApiResponse<ArtisanResponse> me(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(artisans.view(artisans.requireOwn(jwt.getSubject())));
	}

	/** Replaces the profile fields. Names and phone: {@code PUT /api/account/me}. */
	@PutMapping("/me")
	public ApiResponse<ArtisanResponse> update(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ArtisanProfileRequest body) {
		return ApiResponse.ok(artisans.updateOwn(jwt.getSubject(), body));
	}

	/** Replaces the point where travellers may come. Shown to them only with {@code shown: true}. */
	@PutMapping("/visit-point")
	public ApiResponse<VisitPoint> updateVisitPoint(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody VisitPointRequest body) {
		return ApiResponse.ok(artisans.updateVisitPoint(jwt.getSubject(), body));
	}

	@DeleteMapping("/visit-point")
	public ApiResponse<Void> removeVisitPoint(@AuthenticationPrincipal Jwt jwt) {
		artisans.updateVisitPoint(jwt.getSubject(), null);
		return ApiResponse.message("Point removed");
	}
}
