package ma.marocsphere.core.common;

import java.time.Instant;

/**
 * Where travellers may come: an artisan's workshop, or the place where a guide meets people. The partner puts it on the
 * map themselves; it is never worked out from an address. {@code shownAt}: when they agreed to show it to everyone;
 * null, only they and the admins see it (D-204).
 */
public record VisitPoint(double latitude, double longitude, String directions, String hours, Instant shownAt) {

	/** What everyone may see. */
	public record Public(double latitude, double longitude, String directions, String hours) {
	}

	/** Null when there is no point, or when the partner did not agree to show it. */
	public static Public shown(VisitPoint p) {
		return p == null || p.shownAt() == null ? null
				: new Public(p.latitude(), p.longitude(), p.directions(), p.hours());
	}
}
