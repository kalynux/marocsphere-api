package ma.marocsphere.modules.network.models;

/** What a partner does, and what its private page shows. */
public enum PartnerKind {

	/** The host of a riad: proposes a departure to their guests. */
	HOST("HOTE"),

	/** Makes a departure known and follows who joined. Never guides, never takes money. */
	AMBASSADOR("AMB"),

	/** A site or a page that shows the departures to its public. */
	SHOWCASE("VIT"),

	/** Receives the group in the workshop. Never walks with it in the street: that is the guide's work (law 05-12). */
	ANIMATOR("ANI"),

	/** Receives its own departures: the cooperative whose page is on the site (D-217). */
	COOPERATIVE("COO"),

	/** The licensed agency that sells the departure, takes the money and pays the others. */
	AGENCY("AGE");

	private final String prefix;

	PartnerKind(String prefix) {
		this.prefix = prefix;
	}

	/** How its codes start: {@code AMB-MARRAKECH-001}. */
	public String prefix() {
		return prefix;
	}

	/** Sends travellers with its code. */
	public boolean proposes() {
		return this == HOST || this == AMBASSADOR || this == SHOWCASE;
	}
}
