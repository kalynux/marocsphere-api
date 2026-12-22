package ma.marocsphere.modules.bookings.controllers;

import java.time.LocalDate;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.bookings.dto.BookingDtos;
import ma.marocsphere.modules.bookings.models.OfferingType;
import ma.marocsphere.modules.bookings.services.BookingService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * What can be booked, for anyone (3.5, inventory #123): {@code type} is {@code workshop} (a
 * product id), {@code experience} or {@code guide} (a guide id, their private tour).
 */
@RestController
@RequestMapping("/api/public/offerings")
public class PublicOfferingController {

	private final BookingService bookings;

	public PublicOfferingController(BookingService bookings) {
		this.bookings = bookings;
	}

	/** {@code from} / {@code to}: local dates ({@code 2027-01-15}), both included, at most 31 days. */
	@GetMapping("/{type}/{id}/slots")
	public ApiResponse<BookingDtos.SlotsView> slots(@PathVariable String type, @PathVariable String id,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
		OfferingType offeringType = OfferingType.parse(type);
		if (offeringType == null) {
			throw new AppException(ErrorCode.NOT_FOUND, "Unknown offering type: workshop, experience or guide");
		}
		return ApiResponse.ok(bookings.slots(offeringType, id, from, to));
	}
}
