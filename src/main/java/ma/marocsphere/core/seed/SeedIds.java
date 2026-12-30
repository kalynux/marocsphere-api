package ma.marocsphere.core.seed;

import org.bson.types.ObjectId;

/**
 * Fixed ObjectIds for seed documents, so a re-run finds them and references between sets
 * (an artisan's cooperative) need no lookup. Every seed id starts with {@code 5eed}, so a seeded
 * document is recognisable at a glance in mongosh: {@code 5eed00030000000000000002} is
 * artisan n° 2.
 */
public final class SeedIds {

	public static final int USERS = 1;
	public static final int CLIENTS = 2;
	public static final int ARTISANS = 3;
	public static final int GUIDES = 4;
	public static final int DMCS = 5;
	public static final int SUPPORT_AGENTS = 6;
	public static final int COOPERATIVES = 7;
	public static final int LANDMARKS = 8;
	public static final int PRODUCTS = 9;
	public static final int EXPERIENCES = 10;
	public static final int AVAILABILITY_RULES = 11;
	public static final int PLATFORM_REVIEWS = 12;
	public static final int FAVORITES = 13;
	public static final int CONVERSATIONS = 14;
	public static final int MESSAGES = 15;
	public static final int ITINERARIES = 16;
	public static final int ASSISTANT_CONVERSATIONS = 17;
	public static final int ASSISTANT_MESSAGES = 18;
	public static final int CARTS = 19;
	public static final int PAYOUT_ACCOUNTS = 20;
	public static final int RESERVATIONS = 21;
	public static final int PAYMENTS = 22;
	public static final int EARNINGS = 23;
	public static final int PAYOUTS = 24;
	public static final int REVIEWS = 25;
	public static final int ORDERS = 26;
	public static final int CHECKOUTS = 27;
	public static final int POSTS = 28;
	public static final int POST_LIKES = 29;
	public static final int GROUP_MEMBERS = 30;
	public static final int TRIP_GROUPS = 31;
	public static final int TRIP_MEMBERS = 32;
	public static final int TRIP_MESSAGES = 33;
	public static final int TRIP_PROPOSALS = 34;
	public static final int DEPARTURES = 35;
	public static final int DEPARTURE_SEATS = 36;
	public static final int PASSPORTS = 37;
	public static final int NETWORK_PARTNERS = 38;

	private SeedIds() {
	}

	/** The id of seed document {@code n} of {@code group}: 24 hex characters, prefix {@code 5eed}. */
	public static ObjectId of(int group, int n) {
		return new ObjectId(String.format("5eed%04x%016x", group, n));
	}
}
