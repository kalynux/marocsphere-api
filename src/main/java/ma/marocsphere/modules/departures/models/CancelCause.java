package ma.marocsphere.modules.departures.models;

/** The apps translate it. {@code HOST} and {@code STAFF} come with a reason someone wrote. */
public enum CancelCause {

	/** Too few people on the day to decide. */
	MINIMUM_NOT_REACHED,
	/** Staff did not answer before its day to decide. */
	NOT_APPROVED,
	HOST,
	STAFF,
	/** The guide closed their account. */
	HOST_LEFT
}
