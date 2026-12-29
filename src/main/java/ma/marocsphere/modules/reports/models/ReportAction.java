package ma.marocsphere.modules.reports.models;

/** What staff decided about a case (P3.4). The people who reported never learn which. */
public enum ReportAction {

	DISMISSED,
	/** The product, the experience or the review. */
	HIDDEN,
	/** The account of the item's owner. */
	SUSPENDED
}
