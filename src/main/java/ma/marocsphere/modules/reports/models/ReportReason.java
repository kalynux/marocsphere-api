package ma.marocsphere.modules.reports.models;

/** Why a person reports an item (P3.4, D-94). The apps translate it: never rename one. */
public enum ReportReason {

	SCAM, FALSE_INFORMATION,
	/** Fake, or copied from someone else's work. */
	COUNTERFEIT,
	/** Insults, hate, harassment. */
	OFFENSIVE, SEXUAL_OR_VIOLENT,
	/** Asks to pay outside MarocSphere. */
	PAYMENT_OUTSIDE, SPAM,
	/** The note says what. */
	OTHER
}
