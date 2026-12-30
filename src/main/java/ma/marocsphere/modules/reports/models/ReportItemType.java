package ma.marocsphere.modules.reports.models;

/** What a person can report (P3.4). Stored: never rename one. */
public enum ReportItemType {

	PRODUCT, EXPERIENCE, ARTISAN, GUIDE,
	/** A review of an artisan or a guide. */
	REVIEW,
	/** One message of a conversation between a client and an artisan or guide. */
	MESSAGE,
	/** A traveller's post (P6.1). */
	POST
}
