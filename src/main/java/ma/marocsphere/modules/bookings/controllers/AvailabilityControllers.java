package ma.marocsphere.modules.bookings.controllers;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.bookings.dto.BookingDtos;
import ma.marocsphere.modules.bookings.services.AvailabilityService;
import ma.marocsphere.modules.bookings.services.OfferingResolver;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * The weekly availability each provider sets on their offerings (3.5, inventory #37 and the
 * guide's schedule): a product's workshop, an experience, the guide's private tour. GET answers an
 * empty week when none is set yet; PUT replaces it whole.
 */
public final class AvailabilityControllers {

	private AvailabilityControllers() {
	}

	@RestController
	@PreAuthorize("hasRole('ARTISAN')")
	public static class Artisan {

		private final OfferingResolver offerings;
		private final AvailabilityService availability;

		public Artisan(OfferingResolver offerings, AvailabilityService availability) {
			this.offerings = offerings;
			this.availability = availability;
		}

		@GetMapping("/api/artisan/products/{id}/availability")
		public ApiResponse<BookingDtos.AvailabilityView> get(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
			return ApiResponse.ok(availability.view(offerings.ownWorkshop(jwt.getSubject(), id)));
		}

		@PutMapping("/api/artisan/products/{id}/availability")
		public ApiResponse<BookingDtos.AvailabilityView> put(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
				@Valid @RequestBody BookingDtos.AvailabilityRequest body) {
			return ApiResponse.ok(availability.replace(offerings.ownWorkshop(jwt.getSubject(), id), body));
		}
	}

	@RestController
	@PreAuthorize("hasRole('GUIDE')")
	public static class Guide {

		private final OfferingResolver offerings;
		private final AvailabilityService availability;

		public Guide(OfferingResolver offerings, AvailabilityService availability) {
			this.offerings = offerings;
			this.availability = availability;
		}

		@GetMapping("/api/guide/experiences/{id}/availability")
		public ApiResponse<BookingDtos.AvailabilityView> experience(@AuthenticationPrincipal Jwt jwt,
				@PathVariable String id) {
			return ApiResponse.ok(availability.view(offerings.ownExperience(jwt.getSubject(), id)));
		}

		@PutMapping("/api/guide/experiences/{id}/availability")
		public ApiResponse<BookingDtos.AvailabilityView> putExperience(@AuthenticationPrincipal Jwt jwt,
				@PathVariable String id, @Valid @RequestBody BookingDtos.AvailabilityRequest body) {
			return ApiResponse.ok(availability.replace(offerings.ownExperience(jwt.getSubject(), id), body));
		}

		@GetMapping("/api/guide/private-tour/availability")
		public ApiResponse<BookingDtos.AvailabilityView> privateTour(@AuthenticationPrincipal Jwt jwt) {
			return ApiResponse.ok(availability.view(offerings.ownPrivateTour(jwt.getSubject())));
		}

		@PutMapping("/api/guide/private-tour/availability")
		public ApiResponse<BookingDtos.AvailabilityView> putPrivateTour(@AuthenticationPrincipal Jwt jwt,
				@Valid @RequestBody BookingDtos.AvailabilityRequest body) {
			return ApiResponse.ok(availability.replace(offerings.ownPrivateTour(jwt.getSubject()), body));
		}
	}
}
