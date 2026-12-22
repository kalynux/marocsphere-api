package ma.marocsphere.modules.catalog.controllers;

import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.catalog.dto.ProductViews;
import ma.marocsphere.modules.catalog.services.SustainabilityService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Inventory #164: the artisan's sustainability totals and badge counts. */
@RestController
@PreAuthorize("hasRole('ARTISAN')")
public class ArtisanSustainabilityController {

	private final SustainabilityService sustainability;

	public ArtisanSustainabilityController(SustainabilityService sustainability) {
		this.sustainability = sustainability;
	}

	@GetMapping("/api/artisan/sustainability/dashboard")
	public ApiResponse<ProductViews.SustainabilityDashboard> dashboard(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(sustainability.dashboard(jwt.getSubject()));
	}
}
