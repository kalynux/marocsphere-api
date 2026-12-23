package ma.marocsphere.modules.notifications.models;

/**
 * What happened, as a stable code (3.6, D-56): the frontends translate it with {@code data}; the
 * stored French {@code title} / {@code message} are only a fallback. Once a frontend uses a kind,
 * never rename it: add a new one.
 */
public enum NotificationKind {

	/** Paid: the artisan or guide must accept or reject before {@code data.confirmBy}. */
	PROVIDER_BOOKING_TO_ANSWER(NotificationCategory.RESERVATION),
	CLIENT_BOOKING_CONFIRMED(NotificationCategory.RESERVATION),
	/** {@code data.reason}: the provider's. */
	CLIENT_BOOKING_REJECTED(NotificationCategory.RESERVATION),
	/** The provider did not answer in time; nothing was charged. */
	CLIENT_BOOKING_EXPIRED(NotificationCategory.RESERVATION),
	PROVIDER_BOOKING_EXPIRED(NotificationCategory.RESERVATION),
	/** Cancelled by the provider or MarocSphere ({@code data.cancelledBy}); refunded in full. */
	CLIENT_BOOKING_CANCELLED(NotificationCategory.RESERVATION),
	/** Cancelled by the client or MarocSphere ({@code data.cancelledBy}). */
	PROVIDER_BOOKING_CANCELLED(NotificationCategory.RESERVATION),
	/** The session is over: an invitation to review the provider. */
	CLIENT_BOOKING_COMPLETED(NotificationCategory.RESERVATION),
	/**
	 * MarocSphere gave money back after the booking closed (3.12): {@code data.amount} this time,
	 * {@code data.totalRefunded} in all.
	 */
	CLIENT_BOOKING_REFUNDED(NotificationCategory.PAYMENT),
	/** A payout was sent to the artisan or guide: {@code data.amount}, {@code data.reference}. */
	PROVIDER_PAYOUT_PAID(NotificationCategory.PAYMENT),
	/** The bank account payouts go to was changed; if it was not them, they must tell support. */
	PAYOUT_ACCOUNT_CHANGED(NotificationCategory.PAYMENT),
	/** A client reviewed the artisan or guide for the first time ({@code data.rating}). */
	PROVIDER_REVIEW_RECEIVED(NotificationCategory.REVIEW),
	/**
	 * A new message (3.7). Only the first one the recipient has not read: one notification for a
	 * burst. {@code data.conversationType} says which inbox to open.
	 */
	MESSAGE_RECEIVED(NotificationCategory.MESSAGE),
	/** Support closed the user's conversation; writing again opens a new one. */
	SUPPORT_CONVERSATION_CLOSED(NotificationCategory.MESSAGE);

	private final NotificationCategory category;

	NotificationKind(NotificationCategory category) {
		this.category = category;
	}

	public NotificationCategory category() {
		return category;
	}
}
