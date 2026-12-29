package ma.marocsphere.modules.itineraries.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.itineraries.dto.ItineraryDtos;
import ma.marocsphere.modules.itineraries.models.Itinerary;
import ma.marocsphere.modules.itineraries.services.ItineraryService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The client's itineraries (3.8, inventory #36, #93, #94; creation and editing new, D-16, D-60). */
@RestController
@RequestMapping("/api/client/itineraries")
@PreAuthorize("hasRole('CLIENT')")
public class ClientItineraryController {

	private static final Sort RECENT = Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id"));

	private final ItineraryService itineraries;

	public ClientItineraryController(ItineraryService itineraries) {
		this.itineraries = itineraries;
	}

	/** The most recently changed first. */
	@GetMapping
	public ApiResponse<List<ItineraryDtos.ItinerarySummary>> list(@AuthenticationPrincipal Jwt jwt,
			@Valid PageQuery paging) {
		Page<Itinerary> page = itineraries.page(jwt.getSubject(), paging.pageable(RECENT));
		return ApiResponse.page(itineraries.summaries(page.getContent()), PageMeta.from(page));
	}

	@GetMapping("/{id}")
	public ApiResponse<ItineraryDtos.ItineraryView> get(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(itineraries.view(itineraries.own(jwt.getSubject(), id)));
	}

	@PostMapping
	public ResponseEntity<ApiResponse<ItineraryDtos.ItineraryView>> create(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody ItineraryDtos.Request body) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ApiResponse.ok(itineraries.view(itineraries.create(jwt.getSubject(), body))));
	}

	/** The whole itinerary: days and stops as they should be now. */
	@PutMapping("/{id}")
	public ApiResponse<ItineraryDtos.ItineraryView> update(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody ItineraryDtos.Request body) {
		return ApiResponse.ok(itineraries.view(itineraries.update(jwt.getSubject(), id, body)));
	}

	/** Makes the public link, or answers the one there is (D-104). */
	@PostMapping("/{id}/share")
	public ApiResponse<ItineraryDtos.Share> share(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(new ItineraryDtos.Share(itineraries.share(jwt.getSubject(), id)));
	}

	/** The link stops working at once; sharing again makes another one. */
	@DeleteMapping("/{id}/share")
	public ApiResponse<Void> stopSharing(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		itineraries.stopSharing(jwt.getSubject(), id);
		return ApiResponse.message("The link no longer works");
	}

	@DeleteMapping("/{id}")
	public ApiResponse<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		itineraries.delete(jwt.getSubject(), id);
		return ApiResponse.message("Itinerary deleted");
	}
}
