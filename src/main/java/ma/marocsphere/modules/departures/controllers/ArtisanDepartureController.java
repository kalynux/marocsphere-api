package ma.marocsphere.modules.departures.controllers;

import java.util.List;

import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.departures.dto.DepartureDtos;
import ma.marocsphere.modules.departures.services.DepartureService;
import ma.marocsphere.modules.departures.services.DepartureViewer;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The departures an artisan receives for their cooperative (D-217): staff write them, the artisan reads them. */
@RestController
@RequestMapping("/api/artisan/departures")
@PreAuthorize("hasRole('ARTISAN')")
public class ArtisanDepartureController {

	private final DepartureService departures;
	private final DepartureViewer viewer;

	public ArtisanDepartureController(DepartureService departures, DepartureViewer viewer) {
		this.departures = departures;
		this.viewer = viewer;
	}

	@GetMapping
	public ApiResponse<List<DepartureDtos.DepartureView>> list(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(viewer.views(null, departures.receivedBy(jwt.getSubject())));
	}
}
