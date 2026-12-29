package ma.marocsphere.modules.itineraries.controllers;

import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.itineraries.dto.ItineraryDtos;
import ma.marocsphere.modules.itineraries.services.ItineraryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** A trip its client shares by a link (D-104), for whoever has the link. */
@RestController
@RequestMapping("/api/public/itineraries")
public class PublicItineraryController {

	private final ItineraryService itineraries;

	public PublicItineraryController(ItineraryService itineraries) {
		this.itineraries = itineraries;
	}

	@GetMapping("/{token}")
	public ApiResponse<ItineraryDtos.SharedTrip> get(@PathVariable String token) {
		return ApiResponse.ok(itineraries.shared(token));
	}
}
