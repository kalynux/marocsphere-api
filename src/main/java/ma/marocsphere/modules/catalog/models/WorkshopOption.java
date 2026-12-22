package ma.marocsphere.modules.catalog.models;

import ma.marocsphere.core.common.Address;

/**
 * ADR-002 D-1: the artisan teaches how the product is made, a {@code WORKSHOP} offering booked
 * per person in slots (3.5). {@code pricePerPerson} in MAD minor units.
 */
public record WorkshopOption(
		boolean enabled,
		Long pricePerPerson,
		String currency,
		Integer durationMinutes,
		Integer maxParticipants,
		Integer minNoticeHours,
		String description,
		Address meetingAddress) {
}
