package ma.marocsphere.modules.departures.models;

public enum SeatStatus {

	JOINED, LEFT,
	/** By support: they cannot join this departure again. */
	REMOVED
}
