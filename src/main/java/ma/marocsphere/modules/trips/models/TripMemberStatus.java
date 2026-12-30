package ma.marocsphere.modules.trips.models;

/** Where someone stands in a travel group. Stored: never rename one. */
public enum TripMemberStatus {
	/** They asked; the organiser has not answered. */
	REQUESTED,
	/** Support proposed the group to them; they have not answered. */
	INVITED,
	/** Counted in the places, and in the discussion. */
	MEMBER,
	/** The organiser said no, or they refused the invitation. */
	DECLINED,
	/** They left, or took their request back: they may ask again. */
	LEFT,
	/** The organiser or MarocSphere took them out: they cannot ask again. */
	REMOVED
}
