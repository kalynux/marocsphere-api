package ma.marocsphere.modules.departures.events;

import java.util.List;

import ma.marocsphere.modules.departures.models.Departure;

/** Published inside the transaction of the change. {@code departure}: after it. */
public final class DepartureEvents {

	private DepartureEvents() {
	}

	public record Joined(Departure departure, int people) {
	}

	/** Staff read a guide's first one: it is on the site. */
	public record Approved(Departure departure) {
	}

	/** They gave their places back. */
	public record Left(Departure departure, int people) {
	}

	/** Support took their places back. */
	public record Removed(Departure departure, String userId) {
	}

	/** It leaves for sure. {@code byHost}: before the minimum was reached. */
	public record Confirmed(Departure departure, List<String> userIds, boolean byHost) {
	}

	/** {@code userIds}: the travellers who were in it. */
	public record Cancelled(Departure departure, List<String> userIds) {
	}
}
