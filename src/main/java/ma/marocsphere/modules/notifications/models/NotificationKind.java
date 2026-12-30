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
	/** Paid (3.13): the artisan must ship before {@code data.shipBy}. */
	PROVIDER_ORDER_TO_SHIP(NotificationCategory.ORDER),
	/** The client's payment went through: the artisans prepare the parcels. */
	CLIENT_ORDER_PAID(NotificationCategory.ORDER),
	/** {@code data.trackingNumber}, {@code data.carrier}. */
	CLIENT_ORDER_SHIPPED(NotificationCategory.ORDER),
	/** Delivered: an invitation to review the artisan. */
	CLIENT_ORDER_DELIVERED(NotificationCategory.ORDER),
	/** The carrier reports a problem ({@code data.status} DELIVERY_FAILED) or sent it back (RETURNED). */
	CLIENT_ORDER_DELIVERY_PROBLEM(NotificationCategory.ORDER),
	/** Cancelled after payment by the artisan, MarocSphere or the ship-by deadline ({@code data.cancelledBy}); refunded. */
	CLIENT_ORDER_CANCELLED(NotificationCategory.ORDER),
	/** Cancelled by the client, MarocSphere or the ship-by deadline ({@code data.cancelledBy}): do not ship it. */
	PROVIDER_ORDER_CANCELLED(NotificationCategory.ORDER),
	/** The carrier brought the parcel back to the artisan. */
	PROVIDER_ORDER_RETURNED(NotificationCategory.ORDER),
	/**
	 * MarocSphere gave money back on an order (a damaged or lost parcel, 3.13): {@code data.amount}
	 * this time, {@code data.totalRefunded} in all.
	 */
	CLIENT_ORDER_REFUNDED(NotificationCategory.PAYMENT),
	/** A client reviewed the artisan or guide for the first time ({@code data.rating}). */
	PROVIDER_REVIEW_RECEIVED(NotificationCategory.REVIEW),
	/**
	 * A new message (3.7). Only the first one the recipient has not read: one notification for a
	 * burst. {@code data.conversationType} says which inbox to open.
	 */
	MESSAGE_RECEIVED(NotificationCategory.MESSAGE),
	/** Support closed the user's conversation; writing again opens a new one. */
	SUPPORT_CONVERSATION_CLOSED(NotificationCategory.MESSAGE),
	/**
	 * MarocSphere hid a product or an experience (P1.9), or changed the reason: {@code data.reason}.
	 * {@code data.listingType} is PRODUCT or EXPERIENCE.
	 */
	PROVIDER_LISTING_HIDDEN(NotificationCategory.SYSTEM),
	/** MarocSphere shows it again: back on the marketplace if it is published. */
	PROVIDER_LISTING_SHOWN(NotificationCategory.SYSTEM),
	/** Still not answered, and it expires at {@code data.confirmBy} (P2.6). */
	PROVIDER_BOOKING_REMINDER(NotificationCategory.RESERVATION),
	/** Still not shipped, and it is cancelled at {@code data.shipBy} (P2.6). */
	PROVIDER_ORDER_REMINDER(NotificationCategory.ORDER),
	/** Their session is tomorrow (P2.6): {@code data.startAt}, {@code data.meetingPoint}. */
	CLIENT_BOOKING_REMINDER(NotificationCategory.RESERVATION),
	/** A transfer is being prepared (P2.6): {@code data.amount}, {@code data.reference}. */
	PROVIDER_PAYOUT_PREPARED(NotificationCategory.PAYMENT),
	/** The transfer did not go through (P2.6): {@code data.reason}, as staff typed it. */
	PROVIDER_PAYOUT_FAILED(NotificationCategory.PAYMENT),
	/**
	 * Staff decided about what this person reported (P3.4): {@code data.outcome} is ACTION_TAKEN or
	 * NO_PROBLEM_FOUND, never which action.
	 */
	REPORT_DECIDED(NotificationCategory.SYSTEM),
	/**
	 * A post is hidden (P6.1): {@code data.automatic} true when its reports did it, until staff look at it, else
	 * {@code data.reason} is what staff wrote.
	 */
	CLIENT_POST_HIDDEN(NotificationCategory.SYSTEM),
	/** The post is on the site again. */
	CLIENT_POST_SHOWN(NotificationCategory.SYSTEM),
	/** Someone asked to join a travel group (D-212): its organiser answers. {@code data.tripId}, {@code data.tripTitle}. */
	TRIP_REQUEST_RECEIVED(NotificationCategory.MESSAGE),
	/** The organiser accepted them. */
	TRIP_REQUEST_ACCEPTED(NotificationCategory.MESSAGE),
	TRIP_REQUEST_DECLINED(NotificationCategory.MESSAGE),
	/** Support proposes a group to them: they accept or refuse. */
	TRIP_INVITATION(NotificationCategory.MESSAGE),
	/** They were taken out of the group. */
	TRIP_MEMBER_REMOVED(NotificationCategory.MESSAGE),
	/** Only the first message they have not read: one notification for a burst. */
	TRIP_MESSAGE_RECEIVED(NotificationCategory.MESSAGE),
	/** MarocSphere hid the group, or changed the reason: {@code data.reason}. To everyone in it. */
	TRIP_HIDDEN(NotificationCategory.SYSTEM),
	TRIP_SHOWN(NotificationCategory.SYSTEM),
	/** The organiser changed the city or the dates: they say whether they still come. */
	TRIP_CHANGED(NotificationCategory.MESSAGE),
	/** The organiser ended the group. */
	TRIP_CLOSED(NotificationCategory.MESSAGE),
	/** Someone left the group they organise. */
	TRIP_MEMBER_LEFT(NotificationCategory.MESSAGE),
	/** The organiser gave them the group. */
	TRIP_ORGANISER_GIVEN(NotificationCategory.MESSAGE),
	/** Someone joined a guide's departure (D-213): {@code data.departureId}, {@code data.departureTitle}, {@code data.people}. */
	PROVIDER_DEPARTURE_JOINED(NotificationCategory.RESERVATION),
	/** Staff read their first one: it is on the site. */
	PROVIDER_DEPARTURE_APPROVED(NotificationCategory.RESERVATION),
	/** They gave their places back: {@code data.people}. */
	PROVIDER_DEPARTURE_LEFT(NotificationCategory.RESERVATION),
	/** Enough people are in: the guide leaves. */
	PROVIDER_DEPARTURE_CONFIRMED(NotificationCategory.RESERVATION),
	/** Not by the guide: {@code data.cause} is MINIMUM_NOT_REACHED, NOT_APPROVED or STAFF, with {@code data.reason}. */
	PROVIDER_DEPARTURE_CANCELLED(NotificationCategory.RESERVATION),
	/** It leaves for sure: {@code data.startAt}, {@code data.meetingPoint}. */
	CLIENT_DEPARTURE_CONFIRMED(NotificationCategory.RESERVATION),
	/** {@code data.cause} is MINIMUM_NOT_REACHED, HOST, STAFF or HOST_LEFT; {@code data.reason} with HOST and STAFF. */
	CLIENT_DEPARTURE_CANCELLED(NotificationCategory.RESERVATION),
	/** Support took their places back. */
	CLIENT_DEPARTURE_REMOVED(NotificationCategory.RESERVATION),
	/** They waited for places, and are in (D-214). */
	CLIENT_DEPARTURE_PLACE_FOUND(NotificationCategory.RESERVATION),
	/** It leaves in three days: they say whether they still come (D-214). */
	CLIENT_DEPARTURE_STILL_COMING(NotificationCategory.RESERVATION);

	private final NotificationCategory category;

	NotificationKind(NotificationCategory category) {
		this.category = category;
	}

	public NotificationCategory category() {
		return category;
	}
}
