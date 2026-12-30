package ma.marocsphere.modules.mail.models;

import ma.marocsphere.modules.users.models.EmailTopic;

/**
 * Every mail MarocSphere sends. Its words are in {@code resources/mail/messages_<language>.properties},
 * under {@link #key()}: {@code .subject}, {@code .title}, {@code .body} (a blank line starts a new
 * paragraph) and, when the mail has a button, {@code .button}. A new one needs them in the three
 * languages ({@code MailTemplatesTests}).
 *
 * <p>A template with a {@link #topic()} can be switched off by the person (D-78): {@code MailService} does
 * not write it for them, and puts the link that stops it in the others.
 */
public enum MailTemplate {

	/** The setup check: {@code java -jar app.jar mail test --to <address>}. */
	TEST("test"),

	/** The link that confirms the address of an account, good for 48 hours (D-84). */
	EMAIL_VERIFICATION("emailVerification"),

	/** To a new address: the link that makes it the account's, good for one hour (D-86). */
	EMAIL_CHANGE("emailChange"),
	/** To the address the account has: another one was asked for. Never says which. */
	EMAIL_CHANGE_ASKED("emailChangeAsked"),
	/** To the address the account had: it was replaced. Never says by which. */
	EMAIL_CHANGED("emailChanged"),

	/** The link that replaces a forgotten password, good for one hour (D-83). */
	PASSWORD_RESET("passwordReset"),

	/** The password was changed, by a reset or from the profile (D-83). */
	PASSWORD_CHANGED("passwordChanged"),

	/** Many wrong passwords on the account (D-82): {0} how many in a row. */
	LOGIN_ALERT("loginAlert"),

	// ── Bookings (P1.2). {0} reference, {1} title, {2} when it starts ──

	/** {3} participants, {4} answer before. */
	BOOKING_TO_ANSWER("bookingToAnswer"),
	/** {3} the price. */
	BOOKING_CONFIRMED("bookingConfirmed"),
	/** {3} the reason. */
	BOOKING_REJECTED("bookingRejected"),
	BOOKING_EXPIRED("bookingExpired"),
	/** To the artisan or guide who did not answer. */
	BOOKING_NOT_ANSWERED("bookingNotAnswered"),
	/** To the client: {3} who cancelled, {4} the reason or nothing, {5} what happens to the money. */
	BOOKING_CANCELLED("bookingCancelled"),
	/** To the artisan or guide: {3} who cancelled, {4} the reason or nothing. */
	BOOKING_CANCELLED_PROVIDER("bookingCancelledProvider"),
	/** {0} reference, {1} title, {2} the amount. */
	BOOKING_REFUNDED("bookingRefunded"),

	/** {3} the booking expires then (P2.6). */
	BOOKING_ANSWER_REMINDER("bookingAnswerReminder"),
	/** To the client: {3} participants, {4} where to meet, {5} the phone to call or nothing (P2.6). */
	BOOKING_SESSION_REMINDER("bookingSessionReminder"),

	// ── Departures (D-213), to the travellers. {0} title, {1} when it starts ──

	/** {2} where to meet, {3} the price per person. */
	DEPARTURE_CONFIRMED("departureConfirmed"),
	/** {2} why. */
	DEPARTURE_CANCELLED("departureCancelled"),
	/** They waited for places, and are in (D-214). {2} where to meet, {3} the price per person. */
	DEPARTURE_PLACE_FOUND("departurePlaceFound"),
	/** Three days before (D-214). {2} where to meet. */
	DEPARTURE_STILL_COMING("departureStillComing"),

	// ── Travel groups (D-212). {0} the group's title. Never who wrote or asked ──

	TRIP_REQUEST("tripRequest", EmailTopic.MESSAGES),
	TRIP_ACCEPTED("tripAccepted"),
	TRIP_INVITATION("tripInvitation", EmailTopic.MESSAGES),
	/** {1} the city, {2} the first day, {3} the last one. */
	TRIP_CHANGED("tripChanged"),
	TRIP_CLOSED("tripClosed"),

	// ── Orders (P1.2). {0} reference ──

	/** One per payment: {0} the references, {1} every order with its lines, {2} the total. */
	ORDERS_PAID("ordersPaid"),
	/** {1} the lines, {2} ship before. */
	ORDER_TO_SHIP("orderToShip"),
	/** {1} the lines, {2} ship before (P2.6). */
	ORDER_SHIP_REMINDER("orderShipReminder"),
	/** {1} the tracking number, {2} the carrier. */
	ORDER_SHIPPED("orderShipped"),
	ORDER_DELIVERED("orderDelivered"),
	ORDER_DELIVERY_PROBLEM("orderDeliveryProblem"),
	/** To the client: the parcel went back to the artisan. */
	ORDER_RETURNED("orderReturned"),
	ORDER_RETURNED_ARTISAN("orderReturnedArtisan"),
	/** To the client: {1} who or what cancelled, {2} the reason or nothing, {3} what happens to the money. */
	ORDER_CANCELLED("orderCancelled"),
	/** To the artisan: {1} who or what cancelled, {2} the reason or nothing. */
	ORDER_CANCELLED_ARTISAN("orderCancelledArtisan"),
	/** {1} the amount. */
	ORDER_REFUNDED("orderRefunded"),

	// ── Payouts and listings (P1.2) ──

	/** {0} the amount, {1} the reference. */
	PAYOUT_PAID("payoutPaid"),
	/** The team has it to make (P2.6). {0} the amount, {1} the reference. */
	PAYOUT_PREPARED("payoutPrepared"),
	/** {0} the amount, {1} the reference, {2} the reason, as staff typed it (P2.6). */
	PAYOUT_FAILED("payoutFailed"),
	/** {0} the last 4 digits of the RIB. */
	PAYOUT_ACCOUNT_CHANGED("payoutAccountChanged"),
	/** {0} the listing's title, {1} the reason, as staff wrote it. */
	LISTING_HIDDEN("listingHidden"),
	/** {0} the listing's title. */
	LISTING_SHOWN("listingShown"),

	// ── What a person can switch off (P1.2) ──

	/** {0} the rating. */
	REVIEW_RECEIVED("reviewReceived", EmailTopic.REVIEWS),
	/** To a client, a day later (P2.6): {0} what is over, in a sentence, {1} the artisan or guide to review. */
	REVIEW_INVITATION("reviewInvitation", EmailTopic.REVIEWS),
	/** {0} who wrote. Never what they wrote. */
	MESSAGE_RECEIVED("messageReceived", EmailTopic.MESSAGES),
	SUPPORT_CLOSED("supportClosed", EmailTopic.MESSAGES);

	private final String key;

	private final EmailTopic topic;

	MailTemplate(String key) {
		this(key, null);
	}

	MailTemplate(String key, EmailTopic topic) {
		this.key = key;
		this.topic = topic;
	}

	public String key() {
		return key;
	}

	/** What switches it off; null for a mail that is always sent. */
	public EmailTopic topic() {
		return topic;
	}
}
