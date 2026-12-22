package ma.marocsphere.modules.bookings.controllers;

import ma.marocsphere.modules.users.services.UserService;
import org.springframework.data.domain.Sort;

/** The {@code sort} of every bookings list: {@code newest} (default), {@code start_asc}, {@code start_desc}. */
final class ReservationSorts {

	private ReservationSorts() {
	}

	static Sort of(String sort) {
		if (sort == null || sort.isBlank() || sort.equals("newest")) {
			return Sort.by(Sort.Direction.DESC, "createdAt");
		}
		return switch (sort) {
			case "start_asc" -> Sort.by(Sort.Direction.ASC, "startAt");
			case "start_desc" -> Sort.by(Sort.Direction.DESC, "startAt");
			default -> throw UserService.invalidField("sort", "sort is newest, start_asc or start_desc");
		};
	}
}
