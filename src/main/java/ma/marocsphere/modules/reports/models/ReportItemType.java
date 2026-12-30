package ma.marocsphere.modules.reports.models;

/** What a person can report (P3.4). Stored: never rename one. */
public enum ReportItemType {

	PRODUCT, EXPERIENCE, ARTISAN, GUIDE,
	/** A review of an artisan or a guide. */
	REVIEW,
	/** One message of a conversation between a client and an artisan or guide. */
	MESSAGE,
	/** A traveller's post (P6.1). */
	POST,
	/** A travel group: its title and its description (D-212). */
	TRIP,
	/** One message of the private discussion of a travel group (D-212). */
	TRIP_MESSAGE
}
