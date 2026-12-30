package ma.marocsphere.core.database;

/**
 * The physical name of every MongoDB collection, in one place — like wi-mall's
 * {@code core/database/collections.ts}. {@code @Document(Collections.X)} and every migration use
 * these constants, so a collection is never named by a free-typed string.
 *
 * <p>Each module adds its collections here when it is ported (Step 3).
 */
public final class Collections {

	/** The migration ledger. Written only by {@link MigrationRunner}. */
	public static final String SCHEMA_MIGRATIONS = "schema_migrations";

	/** Logged-out (revoked) JWTs, until they would have expired anyway. TTL index. */
	public static final String TOKEN_BLACKLIST = "token_blacklist";

	// ── Accounts (ADR-001 D-2). First written by the seed (2.3); owned by 3.1 / 3.2 / 3.7. ──

	public static final String USERS = "users";

	public static final String CLIENTS = "clients";

	public static final String ARTISANS = "artisans";

	public static final String GUIDES = "guides";

	public static final String DMCS = "dmcs";

	public static final String SUPPORT_AGENTS = "support_agents";

	public static final String COOPERATIVES = "cooperatives";

	// ── Catalog (ADR-001 § 8). Owned by 3.3. ──

	public static final String PRODUCTS = "products";

	// ── Experiences (ADR-001 § 9). Owned by 3.4. ──

	public static final String EXPERIENCES = "experiences";

	// ── Bookings (ADR-002). Owned by 3.5. ──

	/** Weekly opening windows of an offering (ADR-002 D-2); slots are computed from them. */
	public static final String AVAILABILITY_RULES = "availability_rules";

	public static final String RESERVATIONS = "reservations";

	/**
	 * One document per artisan or guide that has been booked. Every booking transaction writes
	 * its provider's, so two bookings of the same provider can never commit side by side (D-55).
	 */
	public static final String PROVIDER_LOCKS = "provider_locks";

	// ── Payments (ADR-002 D-7). Bookings in 3.5, orders in 3.13. ──

	public static final String PAYMENTS = "payments";

	/** Every Stripe webhook event received, once (unique id, kept 45 days): a replay changes nothing (3.12). */
	public static final String PAYMENT_WEBHOOK_EVENTS = "payment_webhook_events";

	/**
	 * What MarocSphere owes each artisan and guide (ADR-002 D-8, 3.12): one line per charged
	 * booking or delivered order (3.13), plus adjustments for refunds made after a payout.
	 */
	public static final String EARNINGS = "earnings";

	/** A bank transfer to an artisan or guide, grouping released earnings (3.12). */
	public static final String PAYOUTS = "payouts";

	/** The bank account each artisan and guide is paid on, one each (3.12). */
	public static final String PAYOUT_ACCOUNTS = "payout_accounts";

	// ── Background jobs (ADR-002 D-10). ──

	/** ShedLock's lock per job, so two copies of the API never run the same job at once. */
	public static final String JOB_LOCKS = "shedlock";

	/** How the runs of each job ended: one document per job (launch plan P1.13, D-85). */
	public static final String JOB_RUNS = "job_runs";

	/** What a person was reminded of, once and for ever: one document per reminder (launch plan P2.6, D-90). */
	public static final String REMINDERS = "reminders";

	// ── Reviews, favorites, notifications (ADR-001 § 10). Owned by 3.6. ──

	/** A client's review of an artisan or guide: one per client and provider (D-56). */
	public static final String REVIEWS = "reviews";

	/** A user's review of MarocSphere itself, shown once an admin approves it. */
	public static final String PLATFORM_REVIEWS = "platform_reviews";

	public static final String FAVORITES = "favorites";

	public static final String NOTIFICATIONS = "notifications";

	/** The reports on one item until staff decide (launch plan P3.4, D-94); at most one open per item. */
	public static final String REPORT_CASES = "report_cases";

	// ── Messaging and support (ADR-001 § 11). Owned by 3.7; the assistant joins in 3.9. ──

	/** A client and an artisan or guide, or a user and support: who talks, and the list's summary. */
	public static final String CONVERSATIONS = "conversations";

	public static final String MESSAGES = "messages";

	// ── Places (ADR-001 § 12). Owned by 3.8. ──

	public static final String LANDMARKS = "landmarks";

	/** A client's trip plan: days of stops at landmarks, experiences, artisans and guides. */
	public static final String ITINERARIES = "itineraries";

	/** A client's conversations with the AI assistant (3.9, D-63). */
	public static final String ASSISTANT_CONVERSATIONS = "assistant_conversations";

	/** Their messages: the client's and the assistant's replies. */
	public static final String ASSISTANT_MESSAGES = "assistant_messages";

	// ── Cart (3.11, ADR-002 D-4) ──

	/** One per client: products from several artisans, split per artisan at checkout (D-22). */
	public static final String CARTS = "carts";

	// ── Checkout, orders, shipping (3.13, ADR-002 D-4, D-5, D-6) ──

	/** A priced cart for one delivery address, valid {@code CHECKOUT_QUOTE_MINUTES} (TTL). */
	public static final String CHECKOUT_QUOTES = "checkout_quotes";

	/** One artisan's part of a checkout: what was bought, shipped where, and where it stands (D-22). */
	public static final String ORDERS = "orders";

	/** The parcel of an order: carrier, tracking number and its tracking events. */
	public static final String SHIPMENTS = "shipments";

	/** The carrier's label of a shipment (a PDF), private: it carries the client's address. */
	public static final String SHIPPING_LABELS = "shipping_labels";

	// ── Display currencies (3.13, ADR-002 D-9) ──

	/** One document: the latest MAD to EUR / USD rates, for showing prices only (D-39). */
	public static final String FX_RATES = "fx_rates";

	// ── Staff (3.10) ──

	/** Every change made by a staff member: who, what, on which record, when (D-65). */
	public static final String AUDIT_LOG = "audit_log";

	// ── Emails (launch plan P1.1, D-79) ──

	/** Every mail, written with the change that causes it, sent by a job, its text erased afterwards. */
	public static final String MAIL_OUTBOX = "mail_outbox";

	// ── Limits against abuse (launch plan P1.10, D-82) ──

	/** How often an account or an internet address did a limited action in its period. TTL index. */
	public static final String RATE_LIMITS = "rate_limits";

	/** The wrong passwords in a row on one email address, under its fingerprint. TTL index. */
	public static final String LOGIN_ATTEMPTS = "login_attempts";

	/** The one link each account may use now to replace a forgotten password (launch plan P1.3, D-83). TTL index. */
	public static final String PASSWORD_RESETS = "password_resets";

	/** The links sent to confirm an address, and the address each was sent to (launch plan P1.4, D-84). TTL index. */
	public static final String EMAIL_VERIFICATIONS = "email_verifications";

	/** The change of address each account may have waiting, and its link (launch plan P1.5, D-86). TTL index. */
	public static final String EMAIL_CHANGES = "email_changes";

	// ── Community (launch plan P6.1, D-103) ──

	/** What travellers share: text, photos, and what it points at on the site. Drafts too. */
	public static final String POSTS = "posts";

	/** Who likes which post, once each. */
	public static final String POST_LIKES = "post_likes";

	/** The groups of people who share an interest, kept by staff. */
	public static final String INTEREST_GROUPS = "interest_groups";

	/** Who is in which interest group. */
	public static final String GROUP_MEMBERS = "group_members";

	/** Whose posts someone no longer wants to see. */
	public static final String USER_BLOCKS = "user_blocks";

	// ── Travel groups (D-212) ──

	/** Travellers who make a trip together: city, dates, places. */
	public static final String TRIP_GROUPS = "trip_groups";

	/** Who asked for, is invited to, or is in which travel group. */
	public static final String TRIP_MEMBERS = "trip_members";

	/** The private discussion of each travel group. */
	public static final String TRIP_MESSAGES = "trip_messages";

	/** The stops its members propose and vote on. */
	public static final String TRIP_PROPOSALS = "trip_proposals";

	// ── Departures (D-213) ──

	/** What a guide or a cooperative offers on a fixed date, once enough people are in. */
	public static final String DEPARTURES = "departures";

	/** The time a provider keeps for something else than a booking: a departure. */
	public static final String PROVIDER_HOLDS = "provider_holds";

	/** Who joined which departure, and how many they are. */
	public static final String DEPARTURE_SEATS = "departure_seats";

	/** What is known of one object, behind its QR code (D-215). */
	public static final String PASSPORTS = "passports";

	// ── The partners around a departure (D-216) ──

	/** Hosts of riads, ambassadors, animators, agencies: no account, a private link. */
	public static final String NETWORK_PARTNERS = "network_partners";

	/** Who sells a departure and how its price is shared, one per departure. */
	public static final String DEPARTURE_DEALS = "departure_deals";

	/** What the agencies wrote that travellers paid them. */
	public static final String DEPARTURE_RECEIPTS = "departure_receipts";

	/** What partners told staff about a departure. */
	public static final String PARTNER_REPORTS = "partner_reports";

	/** Who asks to work with MarocSphere, until staff answer (D-217). */
	public static final String PARTNER_APPLICATIONS = "partner_applications";

	/** The last day of each WhatsApp conversation with the assistant, under a fingerprint of its number (D-217). */
	public static final String WHATSAPP_CHATS = "whatsapp_chats";

	private Collections() {
	}
}
