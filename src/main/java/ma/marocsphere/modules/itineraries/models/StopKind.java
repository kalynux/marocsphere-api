package ma.marocsphere.modules.itineraries.models;

/** What a stop points at (D-60): a landmark, the marketplace, or nothing (a free note). */
public enum StopKind {
	LANDMARK, EXPERIENCE, ARTISAN, GUIDE, NOTE;

	public boolean linked() {
		return this != NOTE;
	}
}
