package ma.marocsphere.modules.departures.models;

public enum SeatStatus {

	JOINED, LEFT,
	/** It is full: the first who fits gets the places that are given back (D-214). */
	WAITING,
	/** By support: they cannot join this departure again. */
	REMOVED
}
