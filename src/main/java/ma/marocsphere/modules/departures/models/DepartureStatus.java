package ma.marocsphere.modules.departures.models;

/**
 * {@code PROPOSED}: a guide's first one, which staff read before it is on the site. {@code OPEN}: it leaves once enough
 * people are in. {@code CONFIRMED}: it leaves, and stays confirmed.
 */
public enum DepartureStatus {

	PROPOSED, OPEN, CONFIRMED, CANCELLED
}
