package ma.marocsphere.modules.stats.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import ma.marocsphere.modules.departures.models.DepartureStatus;

/** What {@code GET /api/admin/stats/todo} answers (D-217). */
public final class TodoDtos {

	private TodoDtos() {
	}

	/** What waits for staff, the most urgent first. Never rename one: the dashboard has its words. */
	public enum TodoKind {
		REPORT, PARTNER_REPORT, ORDER_LATE, DELIVERY_FAILED, DEPARTURE_TO_READ, DEPARTURE_SHORT, DEPARTURE_WITHOUT_AGENCY,
		GUIDE_TO_CERTIFY, APPLICATION, LICENCE_TO_CHECK, ANIMATOR_TO_TRAIN, PARTNER_WITHOUT_LINK, PAYOUT
	}

	public record TodoItem(TodoKind kind, long count) {
	}

	/** {@code sold}: its agency agreed to sell it at today's price. */
	public record NextDeparture(String id, String title, String city, LocalDate startDate, String startTime,
			DepartureStatus status, LocalDate decideBy, int peopleCount, int minPeople, int maxPeople, boolean sold,
			boolean paused, boolean hostOnSite) {
	}

	/** {@code items}: those above 0 that the caller may deal with. {@code nextDepartures}: null when they may not read them. */
	public record Todo(Instant generatedAt, List<TodoItem> items, List<NextDeparture> nextDepartures) {
	}
}
