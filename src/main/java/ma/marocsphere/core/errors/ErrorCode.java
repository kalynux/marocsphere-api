package ma.marocsphere.core.errors;

import org.springframework.http.HttpStatus;

/**
 * The registry of every error code the API can return — the Java version of wi-mall's
 * {@code ERROR_CODES}. The frontends switch on {@code error.code}, never on the message.
 *
 * <p>Rules:
 * <ul>
 *   <li>A code is {@code DOMAIN_WHAT}: the prefix names the module ({@code AUTH_}, {@code CATALOG_},
 *       {@code ORDER_}, …).</li>
 *   <li>Once a frontend uses a code, never rename it: add a new one instead.</li>
 *   <li>Each module adds its own codes here when it is ported (Step 3).</li>
 * </ul>
 */
public enum ErrorCode {

	// ── Generic ────────────────────────────────────────────────────────────────
	VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Validation failed"),
	REQUEST_MALFORMED(HttpStatus.BAD_REQUEST, "The request body or parameters could not be read"),
	NOT_FOUND(HttpStatus.NOT_FOUND, "Resource not found"),
	METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "This HTTP method is not allowed here"),
	UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported content type"),
	CONFLICT(HttpStatus.CONFLICT, "The request conflicts with the current state"),
	/** Too many calls, or too many wrong passwords: {@code details.retryAfterSeconds} says when to try again (P1.10). */
	RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "Too many attempts, try again later"),
	/** The link of a mail that stops a kind of mail was changed or is no longer valid (P1.2). */
	EMAIL_STOP_LINK_INVALID(HttpStatus.BAD_REQUEST, "This link is no longer valid: use the switches of your profile"),
	INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong"),

	// ── Auth ───────────────────────────────────────────────────────────────────
	AUTH_MISSING_TOKEN(HttpStatus.UNAUTHORIZED, "Authentication token required"),
	AUTH_TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "Invalid token"),
	AUTH_TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "Access token expired"),
	AUTH_TOKEN_REVOKED(HttpStatus.UNAUTHORIZED, "This session has ended, please sign in again"),
	AUTH_FORBIDDEN(HttpStatus.FORBIDDEN, "You do not have access to this resource"),
	/** Unknown email or wrong password: deliberately the same answer for both. */
	AUTH_INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Email or password is incorrect"),
	AUTH_ACCOUNT_SUSPENDED(HttpStatus.FORBIDDEN, "This account is suspended"),
	/** A role with no dashboard yet (DMC, D-18 / D-36). */
	AUTH_ROLE_NO_DASHBOARD(HttpStatus.FORBIDDEN, "This type of account cannot sign in yet"),
	/** Sign-up asked for a role that cannot be self-created (only CLIENT, ARTISAN, GUIDE can). */
	AUTH_ROLE_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "This type of account cannot be created by sign-up"),
	AUTH_EMAIL_TAKEN(HttpStatus.CONFLICT, "An account already exists with this email"),
	/**
	 * Password change with a wrong current password. 400, not 401: to a frontend every 401 means
	 * "signed out", and the user is still signed in.
	 */
	AUTH_WRONG_PASSWORD(HttpStatus.BAD_REQUEST, "The current password is incorrect"),
	/** A password reset link that was used, replaced by a newer one, has expired, or never existed (P1.3). */
	AUTH_RESET_LINK_INVALID(HttpStatus.BAD_REQUEST, "This link is no longer valid: ask for a new one"),

	/**
	 * An address confirmation link that has expired or never existed, or of an address the account left (P1.4); or
	 * a change of address that was used, replaced, cancelled or has expired, or that another account asked (P1.5).
	 */
	AUTH_EMAIL_LINK_INVALID(HttpStatus.BAD_REQUEST, "This link is no longer valid: ask for a new one"),
	/** A change of address to the one the account has (P1.5). */
	EMAIL_UNCHANGED(HttpStatus.BAD_REQUEST, "This is already the email address of your account"),
	/** The account must confirm its address first (P1.4, {@code VerifiedEmailRoutes}). */
	EMAIL_NOT_VERIFIED(HttpStatus.FORBIDDEN, "Confirm your email address first: open the link we sent you"),
	/** No link can be sent: the mail server said this address does not exist (P1.4, D-79). */
	EMAIL_UNDELIVERABLE(HttpStatus.CONFLICT, "This email address does not receive mail: contact support"),

	// ── Accounts (users) ───────────────────────────────────────────────────────
	ACCOUNT_CLOSED(HttpStatus.CONFLICT, "This account is closed"),

	// ── Clients ────────────────────────────────────────────────────────────────
	CLIENT_ADDRESS_LIMIT_REACHED(HttpStatus.CONFLICT, "At most 10 addresses can be saved"),

	// ── Guides ─────────────────────────────────────────────────────────────────
	/** A guide asked to be listed or bookable before an admin certified them. */
	GUIDE_NOT_CERTIFIED(HttpStatus.CONFLICT, "The guide must be certified first"),

	// ── Cooperatives ───────────────────────────────────────────────────────────
	COOPERATIVE_NAME_TAKEN(HttpStatus.CONFLICT, "A cooperative with this name already exists"),
	/** Delete refused while artisans belong to it: merge it into another one instead. */
	COOPERATIVE_IN_USE(HttpStatus.CONFLICT, "Artisans belong to this cooperative"),
	/** {@code details.missing}: {@code city}, {@code story} (D-211). */
	COOPERATIVE_NOT_PUBLISHABLE(HttpStatus.CONFLICT, "The cooperative is missing what its page needs"),
	COOPERATIVE_LICENCE_LIMIT_REACHED(HttpStatus.CONFLICT, "A cooperative has at most 20 licences"),

	// ── Catalog ────────────────────────────────────────────────────────────────
	PRODUCT_NOT_PUBLISHABLE(HttpStatus.CONFLICT, "The product is missing what a published product needs"),
	PRODUCT_HIDDEN(HttpStatus.CONFLICT, "MarocSphere hid this product: it cannot be published until it is shown again"),
	PRODUCT_IMAGE_LIMIT_REACHED(HttpStatus.CONFLICT, "A product has at most 10 images"),
	EXPERIENCE_NOT_PUBLISHABLE(HttpStatus.CONFLICT, "The experience is missing what a published experience needs"),
	EXPERIENCE_HIDDEN(HttpStatus.CONFLICT, "MarocSphere hid this experience: it cannot be published until it is shown again"),
	EXPERIENCE_IMAGE_LIMIT_REACHED(HttpStatus.CONFLICT, "An experience has at most 10 images"),

	// ── Bookings ───────────────────────────────────────────────────────────────
	/** Off the marketplace, the workshop or private tour is switched off, or it has no price yet. */
	BOOKING_NOT_BOOKABLE(HttpStatus.CONFLICT, "This cannot be booked at the moment"),
	/** Not an offered slot, inside the notice, blocked, or the provider is busy at that time. */
	BOOKING_SLOT_UNAVAILABLE(HttpStatus.CONFLICT, "This time is not available"),
	BOOKING_SLOT_FULL(HttpStatus.CONFLICT, "Not enough places are left at this time"),
	/** e.g. accepting a booking that was cancelled meanwhile. */
	BOOKING_INVALID_STATUS(HttpStatus.CONFLICT, "The booking cannot do this in its current status"),

	// ── Payments ───────────────────────────────────────────────────────────────
	PAYMENT_NOT_PAYABLE(HttpStatus.CONFLICT, "This payment is not waiting to be paid"),
	PAYMENT_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "Payment is unavailable, try again"),
	/** A webhook whose signature is missing, wrong or too old: not from Stripe, or replayed. */
	WEBHOOK_SIGNATURE_INVALID(HttpStatus.BAD_REQUEST, "The webhook signature is not valid"),
	/** An admin refund on a booking that was not charged, or with nothing left to give back. */
	BOOKING_NOT_REFUNDABLE(HttpStatus.CONFLICT, "Nothing is left to refund on this booking"),

	// ── Earnings and payouts ───────────────────────────────────────────────────
	/** The artisan or guide has not given the bank account to pay them on. */
	PAYOUT_ACCOUNT_MISSING(HttpStatus.CONFLICT, "No payout account: the artisan or guide must add one first"),
	/** 24 digits, but the last two (the check key) do not match the others: mistyped (P1.11). */
	PAYOUT_ACCOUNT_RIB_INVALID(HttpStatus.BAD_REQUEST, "The RIB is not valid: check its digits"),
	PAYOUT_NOTHING_DUE(HttpStatus.CONFLICT, "Nothing is due to this artisan or guide yet"),
	/** e.g. marking paid a payout already marked failed. */
	PAYOUT_INVALID_STATUS(HttpStatus.CONFLICT, "The payout cannot do this in its current status"),

	// ── Reviews and favorites ──────────────────────────────────────────────────
	/** Only a client with a completed booking of this artisan or guide can review them (D-56). */
	REVIEW_NOT_ALLOWED(HttpStatus.CONFLICT, "Only a client with a completed booking can review"),
	FAVORITE_LIMIT_REACHED(HttpStatus.CONFLICT, "At most 500 favorites can be saved"),

	// ── Cart ───────────────────────────────────────────────────────────────────

	/** The product is on the marketplace but cannot be bought (workshop only, sale switched off). */
	CART_PRODUCT_NOT_FOR_SALE(HttpStatus.CONFLICT, "This product cannot be bought online"),
	/** More than the stock asked for; {@code details.stock} says how many are left. */
	CART_NOT_ENOUGH_STOCK(HttpStatus.CONFLICT, "Not enough of this product in stock"),
	CART_LINE_LIMIT_REACHED(HttpStatus.CONFLICT, "At most 50 different products can be in the cart"),

	// ── Checkout, orders, shipping (3.13) ─────────────────────────────────────

	/** A line of the cart is unavailable or short of stock: the cart view says which. */
	CHECKOUT_CART_NOT_READY(HttpStatus.CONFLICT, "Some products in the cart cannot be bought now"),
	/** An artisan of the cart cannot ship to this address: the quote's {@code groups[].problem} says why. */
	CHECKOUT_NOT_SHIPPABLE(HttpStatus.CONFLICT, "Part of the cart cannot be shipped to this address"),
	CHECKOUT_QUOTE_EXPIRED(HttpStatus.CONFLICT, "The quote has expired: ask for a new one"),
	/** The cart or its prices changed since the quote: ask for a new one. */
	CHECKOUT_QUOTE_STALE(HttpStatus.CONFLICT, "The cart changed since the quote: ask for a new one"),
	ORDER_INVALID_STATUS(HttpStatus.CONFLICT, "The order cannot do this in its current status"),
	ORDER_NOT_REFUNDABLE(HttpStatus.CONFLICT, "Nothing is left to refund on this order"),
	/** The artisan must add a pick-up address before shipping. */
	ORDER_NO_PICKUP_ADDRESS(HttpStatus.CONFLICT, "Add a pick-up address before shipping"),
	/** The carrier could not be reached: nothing changed, try again. */
	SHIPPING_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "Shipping is unavailable, try again"),

	// ── Messaging and support ──────────────────────────────────────────────────
	/** An artisan or guide may open a conversation only with a client who booked them (D-58). */
	MESSAGING_NOT_ALLOWED(HttpStatus.CONFLICT, "You can only write first to a client who booked you"),
	/** The support conversation was closed: the user opens a new one. */
	SUPPORT_CONVERSATION_CLOSED(HttpStatus.CONFLICT, "This conversation is closed"),
	/** Another support agent already answers this conversation. */
	SUPPORT_CONVERSATION_TAKEN(HttpStatus.CONFLICT, "Another agent handles this conversation"),

	// ── Reports (P3.4) ─────────────────────────────────────────────────────────
	/** Their own product, experience, profile, review or message. */
	REPORT_NOT_ALLOWED(HttpStatus.CONFLICT, "You cannot report what is yours"),
	/** Until staff decide; afterwards the same person may report it again. */
	REPORT_ALREADY_OPEN(HttpStatus.CONFLICT, "You already reported this: MarocSphere is looking at it"),
	REPORT_LIMIT_REACHED(HttpStatus.CONFLICT, "Many people reported this already: MarocSphere is looking at it"),
	/** Another staff member decided first, or the conversation of a decided case is asked for. */
	REPORT_CASE_DECIDED(HttpStatus.CONFLICT, "This case is already decided"),
	/** An artisan, a guide or a message: only the account can be suspended. */
	REPORT_NOT_HIDEABLE(HttpStatus.CONFLICT, "Only products, experiences, reviews, posts, travel groups and their messages can be hidden"),

	// ── Community (P6.1, D-103) ────────────────────────────────────────────────
	/** Turned off on this deployment ({@code COMMUNITY_ENABLED=false}): trying again changes nothing. */
	COMMUNITY_DISABLED(HttpStatus.SERVICE_UNAVAILABLE, "The community is turned off"),
	/** Neither text nor photo. */
	POST_EMPTY(HttpStatus.CONFLICT, "Write something or add a photo before you publish"),
	/** A published post is never changed, only deleted. */
	POST_ALREADY_PUBLISHED(HttpStatus.CONFLICT, "This post is published: it can be deleted, not changed"),
	POST_IMAGE_LIMIT_REACHED(HttpStatus.CONFLICT, "A post has at most 10 photos"),
	/** Only members post in a group. */
	GROUP_NOT_JOINED(HttpStatus.CONFLICT, "Join this group before you post in it"),
	/** Another group has this slug, maybe an archived one. */
	GROUP_EXISTS(HttpStatus.CONFLICT, "A group already has this address"),
	BLOCK_NOT_ALLOWED(HttpStatus.CONFLICT, "You cannot block yourself"),
	BLOCK_LIMIT_REACHED(HttpStatus.CONFLICT, "At most 500 people can be blocked"),

	// ── Travel groups (D-212) ─────────────────────────────────────────────────
	/** Closed, over, or hidden by MarocSphere: it can only be read. */
	TRIP_CLOSED(HttpStatus.CONFLICT, "This travel group is closed"),
	TRIP_FULL(HttpStatus.CONFLICT, "This travel group has no place left"),
	/** They were declined or taken out once. */
	TRIP_REQUEST_REFUSED(HttpStatus.CONFLICT, "This traveller cannot join this group"),
	TRIP_REQUEST_LIMIT_REACHED(HttpStatus.CONFLICT, "At most 10 requests can wait for an answer"),
	TRIP_LIMIT_REACHED(HttpStatus.CONFLICT, "At most 5 travel groups can be open at once"),
	/** The organiser closes the group, never leaves it. */
	TRIP_ORGANISER_STAYS(HttpStatus.CONFLICT, "The organiser closes the group, or gives it to another member first"),
	TRIP_ORGANISER_ONLY(HttpStatus.FORBIDDEN, "Only the organiser of the group does this"),
	TRIP_PROPOSAL_EXISTS(HttpStatus.CONFLICT, "Someone proposed this already for this day: vote for it"),
	TRIP_PROPOSAL_LIMIT_REACHED(HttpStatus.CONFLICT, "A group has at most 100 proposals"),
	/** Nothing to copy: the organiser kept no proposal yet. */
	TRIP_NOTHING_KEPT(HttpStatus.CONFLICT, "The organiser has kept no stop yet"),

	// ── Passports (D-215) ─────────────────────────────────────────────────────
	PASSPORT_INCOMPLETE(HttpStatus.CONFLICT, "A passport needs who made the object, and their agreement"),

	// ── Departures (D-213) ────────────────────────────────────────────────────
	/** Cancelled, started, or its day to decide is over. */
	/** Not 401: the visitor may be signed in as somebody else. */
	NETWORK_KEY_INVALID(HttpStatus.FORBIDDEN, "This private link does not work any more"),
	NETWORK_COMMISSION_NOT_ALLOWED(HttpStatus.CONFLICT, "No commission before the ministry has answered in writing"),
	NETWORK_PARTNER_NOT_READY(HttpStatus.CONFLICT, "This partner is suspended, or their papers were not checked"),
	NETWORK_NOT_ACCEPTED(HttpStatus.CONFLICT, "The agency has not agreed to sell this departure"),
	NETWORK_RECEIPT_EXISTS(HttpStatus.CONFLICT, "This traveller already has a receipt"),
	DEPARTURE_NOT_YET(HttpStatus.CONFLICT, "Not before the day of the departure"),
	DEPARTURE_CLOSED(HttpStatus.CONFLICT, "This departure is closed"),
	DEPARTURE_FULL(HttpStatus.CONFLICT, "Not enough places left in this departure"),
	/** Support took them out once. */
	DEPARTURE_JOIN_REFUSED(HttpStatus.CONFLICT, "This traveller cannot join this departure"),
	DEPARTURE_JOIN_LIMIT_REACHED(HttpStatus.CONFLICT, "At most 10 departures to come can be joined at once"),
	DEPARTURE_LIMIT_REACHED(HttpStatus.CONFLICT, "At most 10 departures to come can be open at once"),
	/** Only a certified guide who is on the marketplace opens one. */
	DEPARTURE_HOST_NOT_LISTED(HttpStatus.CONFLICT, "Only a certified guide who is available can open a departure"),
	/** Someone joined: the dates, the city, the price and the minimum stay as they are. */
	DEPARTURE_LOCKED(HttpStatus.CONFLICT, "Travellers joined: the dates, the city, the price and the minimum no longer change"),
	/** The guide or the artisan has a booking or another departure on these days. */
	PROVIDER_BUSY(HttpStatus.CONFLICT, "There is already a booking or a departure on these days"),
	/** Nobody to leave with. */
	DEPARTURE_EMPTY(HttpStatus.CONFLICT, "Nobody joined this departure yet"),
	/** Staff cancel a guide's departure, but never write it. */
	DEPARTURE_GUIDE_ONLY(HttpStatus.CONFLICT, "Only its guide changes this departure"),

	// ── Landmarks and itineraries ─────────────────────────────────────────────
	/** Another landmark has this name in this zone. */
	LANDMARK_EXISTS(HttpStatus.CONFLICT, "A landmark with this name already exists in this zone"),
	/** A CSV import was refused: {@code details.lines} says which lines are wrong; nothing was imported. */
	LANDMARK_IMPORT_INVALID(HttpStatus.BAD_REQUEST, "The CSV file has errors: nothing was imported"),
	ITINERARY_LIMIT_REACHED(HttpStatus.CONFLICT, "At most 100 itineraries can be saved"),

	// ── Assistant and pricing (3.9) ──────────────────────────────────────────
	/** The assistant workflow could not answer: nothing was saved, the client may send again. */
	ASSISTANT_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "The assistant is unavailable, try again"),
	/** Saving a trip from an assistant reply that has no itinerary draft. */
	ASSISTANT_NO_ITINERARY(HttpStatus.CONFLICT, "This reply has no itinerary to save"),
	PRICING_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "Price predictions are unavailable, try again"),
	/** Turned off on this deployment ({@code AI_PROVIDER=none}, D-77): trying again changes nothing. */
	ASSISTANT_DISABLED(HttpStatus.SERVICE_UNAVAILABLE, "The assistant is turned off"),
	/** Turned off with the assistant (D-77). */
	PRICING_DISABLED(HttpStatus.SERVICE_UNAVAILABLE, "Price predictions are turned off"),

	// ── Uploads ────────────────────────────────────────────────────────────────
	UPLOAD_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "The file is too large (at most 10 MB)"),
	UPLOAD_NOT_AN_IMAGE(HttpStatus.BAD_REQUEST, "The file must be a JPEG, PNG or WebP image"),
	/** An image by its first bytes, but damaged, animated or in colours that cannot be read (P5.2). */
	UPLOAD_IMAGE_UNREADABLE(HttpStatus.BAD_REQUEST, "This photo cannot be read: save it again as a JPEG and retry"),
	/** {@code details}: its {@code width} and {@code height}, and {@code maxMegapixels} (P5.2). */
	UPLOAD_IMAGE_TOO_MANY_PIXELS(HttpStatus.BAD_REQUEST, "This photo has too many pixels: make it smaller and retry"),
	/** Too many photos at once: the upload waited for its turn and did not get it. */
	UPLOAD_BUSY(HttpStatus.SERVICE_UNAVAILABLE, "Many photos are being prepared, try again in a minute"),
	STORAGE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "File storage is unavailable, try again"),

	// ── System ─────────────────────────────────────────────────────────────────
	SYSTEM_NOT_READY(HttpStatus.SERVICE_UNAVAILABLE, "The service is not ready");

	private final HttpStatus status;
	private final String defaultMessage;

	ErrorCode(HttpStatus status, String defaultMessage) {
		this.status = status;
		this.defaultMessage = defaultMessage;
	}

	public HttpStatus status() {
		return status;
	}

	public String defaultMessage() {
		return defaultMessage;
	}
}
