package ma.marocsphere.core.seed.sets;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import ma.marocsphere.config.CommerceProperties;
import ma.marocsphere.config.PaymentProperties;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.seed.SeedContext;
import ma.marocsphere.core.seed.SeedIds;
import ma.marocsphere.core.seed.SeedSet;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.bookings.models.OfferingType;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.bookings.models.Reservation;
import ma.marocsphere.modules.bookings.models.ReservationStatus;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.models.SaleOption;
import ma.marocsphere.modules.catalog.models.WorkshopOption;
import ma.marocsphere.modules.clients.models.Client;
import ma.marocsphere.modules.experiences.models.Experience;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.orders.models.Order;
import ma.marocsphere.modules.orders.models.OrderPaymentStatus;
import ma.marocsphere.modules.orders.models.OrderStatus;
import ma.marocsphere.modules.payments.models.Payment;
import ma.marocsphere.modules.payments.models.PaymentStatus;
import ma.marocsphere.modules.payouts.models.Earning;
import ma.marocsphere.modules.payouts.models.EarningStatus;
import ma.marocsphere.modules.payouts.models.Payout;
import ma.marocsphere.modules.payouts.models.PayoutStatus;
import ma.marocsphere.modules.reviews.models.Review;
import ma.marocsphere.modules.users.models.User;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * What a preview's guides and artisans find in their dashboard: bookings, orders, earnings, a payout for those with a
 * bank account, and reviews. All invented, for the seeded partners only: a partner who signed up starts empty, as in
 * real life. Never on a laptop, where the tests count what the small seed writes.
 *
 * <p>Dates are around the day of the first run, then fixed. Afterwards the API's own jobs move these documents like any
 * other: a request nobody answers expires, a session that took place is completed.
 *
 * <p>Every partner gets the same story and the same ratings: invented data must not rank anyone.
 */
@Component
public class PartnerActivitySeed implements SeedSet {

	private static final int FIRST_CLIENT = 101;
	private static final int CLIENT_USERS = 300;
	private static final ZoneId ZONE = ZoneId.of("Africa/Casablanca");
	private static final String CURRENCY = "MAD";
	/** No character that can be misread, as in the API's own references. */
	private static final String ALPHABET = "23456789ABCDEFGHJKMNPQRSTVWXYZ";

	record Traveller(String firstName, String lastName, String language, String country, String phone, String street,
			String city, String postalCode) {
	}

	/** A booking: its day from today, and where it stands. */
	record Session(int day, ReservationStatus status) {
	}

	record Sale(int day, OrderStatus status) {
	}

	record Opinion(int rating, String comment) {
	}

	static final List<Traveller> TRAVELLERS = List.of(
			new Traveller("Claire", "Dubois", "fr", "FR", "+33 6 00 00 01 01", "4 rue des Tilleuls", "Lyon", "69003"),
			new Traveller("Emma", "Walker", "en", "GB", "+44 7700 000102", "21 Mill Road", "Bristol", "BS1 4DJ"),
			new Traveller("Lucía", "Moreno", "es", "ES", "+34 600 000 103", "Calle Olmo 15", "Sevilla", "41003"),
			new Traveller("Jonas", "Weber", "de", "DE", "+49 1500 000104", "Gartenweg 9", "Hamburg", "20095"),
			new Traveller("Giulia", "Ferri", "it", "IT", "+39 300 000 0105", "Via dei Pini 7", "Bologna", "40121"),
			new Traveller("Sanne", "de Vries", "nl", "NL", "+31 6 00000106", "Kerkstraat 30", "Utrecht", "3511 AB"),
			new Traveller("Miguel", "Santos", "pt", "PT", "+351 900 000 107", "Rua das Flores 12", "Porto", "4050-262"),
			new Traveller("Julie", "Lambert", "fr", "BE", "+32 470 00 01 08", "Rue du Parc 18", "Namur", "5000"));

	static final List<Session> GUIDE_SESSIONS = List.of(
			new Session(-75, ReservationStatus.COMPLETED), new Session(-52, ReservationStatus.COMPLETED),
			new Session(-33, ReservationStatus.COMPLETED), new Session(-24, ReservationStatus.CANCELLED),
			new Session(-16, ReservationStatus.COMPLETED), new Session(-4, ReservationStatus.COMPLETED),
			new Session(4, ReservationStatus.CONFIRMED), new Session(9, ReservationStatus.CONFIRMED),
			new Session(14, ReservationStatus.AWAITING_CONFIRMATION),
			new Session(21, ReservationStatus.AWAITING_CONFIRMATION));

	static final List<Session> WORKSHOP_SESSIONS = List.of(
			new Session(-38, ReservationStatus.COMPLETED), new Session(-13, ReservationStatus.COMPLETED),
			new Session(6, ReservationStatus.CONFIRMED), new Session(17, ReservationStatus.AWAITING_CONFIRMATION));

	static final List<Sale> SALES = List.of(
			new Sale(-70, OrderStatus.DELIVERED), new Sale(-55, OrderStatus.DELIVERED),
			new Sale(-41, OrderStatus.DELIVERED), new Sale(-22, OrderStatus.DELIVERED),
			new Sale(-9, OrderStatus.DELIVERED), new Sale(-5, OrderStatus.SHIPPED),
			new Sale(-2, OrderStatus.TO_SHIP), new Sale(-1, OrderStatus.TO_SHIP));

	static final List<Opinion> GUIDE_OPINIONS = List.of(
			new Opinion(5, "Un moment passionnant, à notre rythme. On a découvert des endroits qu'on n'aurait jamais trouvés seuls."),
			new Opinion(4, "Very kind and full of stories. We only wished it had lasted longer."),
			new Opinion(5, "Una experiencia auténtica, muy bien explicada."));

	static final List<Opinion> ARTISAN_OPINIONS = List.of(
			new Opinion(5, "Très beau travail, emballé avec soin. On sent la main de l'artisan."),
			new Opinion(4, "Beautiful piece, it took a few more days than planned to arrive."),
			new Opinion(5, "Wunderschönes Handwerk, genau wie auf den Fotos."));

	private static final List<String> MESSAGES = List.of(
			"Bonjour, nous venons avec un enfant de huit ans, est-ce adapté ?",
			"Hello! One of us is vegetarian, is that all right?",
			"Hola, ¿podemos empezar un poco más tarde si hace mucho calor?");

	private final MongoTemplate mongo;
	private final BigDecimal commissionPercent;
	private final Duration hold;

	public PartnerActivitySeed(MongoTemplate mongo, CommerceProperties commerce, PaymentProperties payments) {
		this.mongo = mongo;
		this.commissionPercent = commerce.commissionPercent();
		this.hold = Duration.ofDays(payments.earningsHoldDays());
	}

	@Override
	public String id() {
		return "14-partner-activity";
	}

	@Override
	public void apply(SeedContext ctx) {
		if (ctx.staff()) {
			return; // a laptop or a test: the small seed is enough
		}
		int n = FIRST_CLIENT;
		for (Traveller t : TRAVELLERS) {
			AccountsSeed.user(ctx, n + CLIENT_USERS, "client" + n + "@marocsphere.test", Role.CLIENT, t.firstName(),
					t.lastName(), t.language(), t.country());
			AccountsSeed.client(ctx, n, n + CLIENT_USERS, AccountsSeed.address("5eed0002000000000000a" + n,
					t.firstName() + " " + t.lastName(), t.phone(), t.street(), t.city(), t.postalCode(), t.country()));
			n++;
		}
		for (Guide g : seeded(Guide.class, SeedIds.GUIDES)) {
			guide(ctx, g);
		}
		for (Artisan a : seeded(Artisan.class, SeedIds.ARTISANS)) {
			artisan(ctx, a);
		}
	}

	// ── Guides ───────────────────────────────────────────────────────────────

	private void guide(SeedContext ctx, Guide g) {
		List<Experience> outings = seeded(Experience.class, SeedIds.EXPERIENCES).stream()
			.filter(e -> g.getId().equals(e.getGuideId()) && e.isPublic() && e.getPricePerPerson() != null)
			.toList();
		if (outings.isEmpty()) {
			return;
		}
		int partner = number(g.getId());
		Partner p = new Partner(ProviderType.GUIDE, g.getId(), g.getUserId(), Collections.GUIDES);
		List<Earning> earned = new ArrayList<>();
		int opinion = 0;
		for (int k = 0; k < GUIDE_SESSIONS.size(); k++) {
			Session s = GUIDE_SESSIONS.get(k);
			int n = 100_000 + partner * 100 + k;
			Client client = client(partner + k);
			if (client == null) {
				continue; // a dry run on an empty database
			}
			Reservation r;
			// One private tour among the outings, when the guide offers it.
			if (k == 2 && g.getPrivateTour() != null && g.getPrivateTour().enabled()) {
				User account = mongo.findById(g.getUserId(), User.class);
				r = reservation(n, OfferingType.GUIDE, g.getId(), p, client);
				r.setHours(3);
				r.setParticipants(2);
				r.setSnapshot(new Reservation.Snapshot("Private tour with " + (account == null ? "" : account.getFirstName()),
						g.getPrivateTour().pricePerHour(), Reservation.PriceUnit.HOUR, null, null, null, g.getCity()));
				r.setAmount(g.getPrivateTour().pricePerHour() * 3);
				schedule(ctx, r, s, 180);
			}
			else {
				Experience e = outings.get(k % outings.size());
				r = reservation(n, OfferingType.EXPERIENCE, e.getId(), p, client);
				r.setParticipants(1 + k % 3);
				r.setSnapshot(new Reservation.Snapshot(e.getTitle(), e.getPricePerPerson(), Reservation.PriceUnit.PERSON,
						e.getDurationMinutes(), e.getMeetingPoint(), null, e.getCity()));
				r.setAmount(e.getPricePerPerson() * r.getParticipants());
				schedule(ctx, r, s, e.getDurationMinutes());
			}
			Earning earning = book(ctx, n, r, s, k);
			if (earning != null) {
				earned.add(earning);
			}
			if (s.status() == ReservationStatus.COMPLETED && opinion < GUIDE_OPINIONS.size()) {
				review(ctx, n, p, client, GUIDE_OPINIONS.get(opinion++), r.getEndAt().plus(Duration.ofDays(1)));
			}
		}
		payOut(ctx, p, earned);
		rate(ctx, p);
	}

	// ── Artisans ─────────────────────────────────────────────────────────────

	private void artisan(SeedContext ctx, Artisan a) {
		List<Product> products = seeded(Product.class, SeedIds.PRODUCTS).stream()
			.filter(x -> a.getId().equals(x.getArtisanId()) && x.isPublic())
			.toList();
		int partner = number(a.getId());
		Partner p = new Partner(ProviderType.ARTISAN, a.getId(), a.getUserId(), Collections.ARTISANS);
		List<Earning> earned = new ArrayList<>();

		List<Product> workshops = products.stream()
			.filter(x -> x.isWorkshopEnabled() && x.getWorkshop().pricePerPerson() != null
					&& x.getWorkshop().durationMinutes() != null)
			.toList();
		for (int k = 0; k < WORKSHOP_SESSIONS.size() && !workshops.isEmpty(); k++) {
			Session s = WORKSHOP_SESSIONS.get(k);
			int n = 200_000 + partner * 100 + k;
			Client client = client(partner + k);
			if (client == null) {
				continue;
			}
			Product product = workshops.get(k % workshops.size());
			WorkshopOption w = product.getWorkshop();
			Reservation r = reservation(n, OfferingType.WORKSHOP, product.getId(), p, client);
			r.setParticipants(1 + k % 3);
			r.setSnapshot(new Reservation.Snapshot(product.getName(), w.pricePerPerson(), Reservation.PriceUnit.PERSON,
					w.durationMinutes(), null, w.meetingAddress(),
					w.meetingAddress() == null ? null : w.meetingAddress().city()));
			r.setAmount(w.pricePerPerson() * r.getParticipants());
			schedule(ctx, r, s, w.durationMinutes());
			Earning earning = book(ctx, n, r, s, k);
			if (earning != null) {
				earned.add(earning);
			}
		}

		List<Product> sold = products.stream().filter(x -> x.isSaleEnabled() && x.getSale().price() != null).toList();
		int opinion = 0;
		for (int k = 0; k < SALES.size() && !sold.isEmpty(); k++) {
			int n = 300_000 + partner * 100 + k;
			Client client = client(partner + k);
			if (client == null) {
				continue;
			}
			Order o = order(ctx, n, p, client, sold.get(k % sold.size()), SALES.get(k), 1 + k % 2);
			if (o.getStatus() != OrderStatus.DELIVERED) {
				continue;
			}
			Earning e = earning(ctx, p, o.getReference(), o.getPaymentId(), o.getItemsSubtotal(), o.getDeliveredAt());
			e.setSource(new Earning.Source(Earning.SourceType.ORDER, o.getId()));
			e.setOrderId(o.getId());
			if (insertEarning(ctx, n, e, o.getDeliveredAt())) {
				earned.add(e);
			}
			if (opinion < ARTISAN_OPINIONS.size()) {
				review(ctx, n, p, client, ARTISAN_OPINIONS.get(opinion++), o.getDeliveredAt().plus(Duration.ofDays(1)));
			}
		}
		payOut(ctx, p, earned);
		rate(ctx, p);
	}

	private Order order(SeedContext ctx, int n, Partner p, Client client, Product product, Sale sale, int quantity) {
		Instant now = ctx.now().toInstant();
		Instant created = now.plus(Duration.ofDays(sale.day()));
		Instant paid = created.plus(Duration.ofMinutes(4));
		SaleOption option = product.getSale();
		Order o = new Order();
		o.setId(id(SeedIds.ORDERS, n));
		o.setReference(reference("MS-O-", n));
		o.setCheckoutId(id(SeedIds.CHECKOUTS, n));
		o.setClientId(client.getId());
		o.setClientUserId(client.getUserId());
		o.setArtisanId(p.id());
		o.setArtisanUserId(p.userId());
		o.setItems(List.of(new Order.Item(product.getId(), product.getName(), option.price(), quantity, null,
				orZero(option.weightGrams()), orZero(option.lengthCm()), orZero(option.widthCm()),
				orZero(option.heightCm()), option.customs())));
		o.setItemsSubtotal(option.price() * quantity);
		o.setShippingFee(28_000);
		o.setTotal(o.getItemsSubtotal() + o.getShippingFee());
		o.setCurrency(CURRENCY);
		o.setCommissionPercent(commissionPercent);
		o.setShippingAddress(client.getAddresses().getFirst());
		o.setShipping(new Order.Shipping("fake", "Express Worldwide", 4, true));
		o.setPaymentDueBy(created.plus(Duration.ofMinutes(30)));
		o.setPaidAt(paid);
		o.setShipBy(paid.plus(Duration.ofDays(7)));
		o.setPaymentStatus(OrderPaymentStatus.PAID);
		o.setStatus(sale.status());
		o.setPaymentId(id(SeedIds.PAYMENTS, n));

		List<Order.StatusChange> history = new ArrayList<>();
		history.add(new Order.StatusChange(null, OrderStatus.AWAITING_PAYMENT, created, client.getUserId(), "CLIENT", null));
		history.add(new Order.StatusChange(OrderStatus.AWAITING_PAYMENT, OrderStatus.TO_SHIP, paid, null, "SYSTEM", null));
		if (sale.status() == OrderStatus.SHIPPED || sale.status() == OrderStatus.DELIVERED) {
			// No parcel at the carrier: the tracking job has nothing to ask about.
			o.setShippedAt(paid.plus(Duration.ofDays(2)));
			history.add(new Order.StatusChange(OrderStatus.TO_SHIP, OrderStatus.SHIPPED, o.getShippedAt(), p.userId(),
					"ARTISAN", null));
		}
		if (sale.status() == OrderStatus.DELIVERED) {
			o.setDeliveredAt(paid.plus(Duration.ofDays(6)));
			history.add(new Order.StatusChange(OrderStatus.SHIPPED, OrderStatus.DELIVERED, o.getDeliveredAt(), null, "SYSTEM",
					null));
		}
		o.setStatusHistory(history);

		Payment payment = new Payment(Payment.Purpose.ORDER, o.getCheckoutId(), client.getId(), "fake", o.getTotal(), CURRENCY);
		payment.setCaptureMethod("AUTOMATIC");
		payment.setStatus(PaymentStatus.CAPTURED);
		payment.setAmountCaptured(o.getTotal());
		payment.setCapturedAt(paid);
		insertPayment(ctx, n, payment, created);
		insert(ctx, Collections.ORDERS, SeedIds.ORDERS, n, o, created);
		return o;
	}

	// ── Bookings ─────────────────────────────────────────────────────────────

	private Reservation reservation(int n, OfferingType type, String offeringId, Partner p, Client client) {
		Reservation r = new Reservation(id(SeedIds.RESERVATIONS, n), reference("MS-B-", n), type, offeringId, p.type(), p.id(),
				p.userId(), client.getId(), client.getUserId());
		r.setTimezone(ZONE.getId());
		r.setCurrency(CURRENCY);
		r.setCommissionPercent(commissionPercent);
		return r;
	}

	/** At nine in the morning, Moroccan time. */
	private static void schedule(SeedContext ctx, Reservation r, Session s, int minutes) {
		LocalDate day = LocalDate.ofInstant(ctx.now().toInstant(), ZONE).plusDays(s.day());
		r.setStartAt(day.atTime(LocalTime.of(9, 0)).atZone(ZONE).toInstant());
		r.setEndAt(r.getStartAt().plus(Duration.ofMinutes(minutes)));
	}

	/** Writes the booking with its payment and its earning; null when this run wrote no earning. */
	private Earning book(SeedContext ctx, int n, Reservation r, Session s, int k) {
		Instant now = ctx.now().toInstant();
		boolean waiting = s.status() == ReservationStatus.AWAITING_CONFIRMATION;
		Instant created = waiting ? now.minus(Duration.ofHours(3L + k))
				: earliest(r.getStartAt().minus(Duration.ofDays(12)), now.minus(Duration.ofDays(3)));
		Instant paid = created.plus(Duration.ofMinutes(5));
		Instant accepted = created.plus(Duration.ofHours(6));
		String clientUser = r.getClientUserId();
		String role = r.getProviderType().name();

		r.setPaymentId(id(SeedIds.PAYMENTS, n));
		r.setPaymentDueBy(created.plus(Duration.ofMinutes(30)));
		r.setCaptureBefore(paid.plus(Duration.ofDays(7)));
		r.setConfirmBy(paid.plus(Duration.ofDays(6)));
		r.setClientMessage(waiting || k % 4 == 1 ? MESSAGES.get(k % MESSAGES.size()) : null);
		r.setStatus(s.status());

		List<Reservation.StatusChange> history = new ArrayList<>();
		history.add(new Reservation.StatusChange(null, ReservationStatus.PENDING_PAYMENT, created, clientUser, "CLIENT", null));
		history.add(new Reservation.StatusChange(ReservationStatus.PENDING_PAYMENT, ReservationStatus.AWAITING_CONFIRMATION,
				paid, null, "SYSTEM", null));

		Payment payment = new Payment(Payment.Purpose.BOOKING, r.getId(), r.getClientId(), "fake", r.getAmount(), CURRENCY);
		payment.setCaptureBefore(r.getCaptureBefore());
		payment.setStatus(PaymentStatus.AUTHORIZED);
		Earning earning = null;
		if (!waiting) {
			history.add(new Reservation.StatusChange(ReservationStatus.AWAITING_CONFIRMATION, ReservationStatus.CONFIRMED,
					accepted, r.getProviderUserId(), role, null));
			payment.setStatus(PaymentStatus.CAPTURED);
			payment.setAmountCaptured(r.getAmount());
			payment.setCapturedAt(accepted);
		}
		if (s.status() == ReservationStatus.CANCELLED) {
			Instant at = r.getStartAt().minus(Duration.ofDays(5));
			String reason = "Changement de dates de vol";
			history.add(new Reservation.StatusChange(ReservationStatus.CONFIRMED, ReservationStatus.CANCELLED, at, clientUser,
					"CLIENT", reason));
			r.setCancellationReason(reason);
			r.setCancelledBy("CLIENT");
			r.setRefundAmount(r.getAmount());
			payment.setStatus(PaymentStatus.REFUNDED);
			payment.setAmountRefunded(r.getAmount());
			payment.setRefunds(List.of(new Payment.Refund("fake_re_seed_" + n, r.getAmount(), reason, at)));
		}
		if (s.status() == ReservationStatus.COMPLETED) {
			Instant at = r.getEndAt().plus(Duration.ofHours(1));
			history.add(new Reservation.StatusChange(ReservationStatus.CONFIRMED, ReservationStatus.COMPLETED, at,
					r.getProviderUserId(), role, null));
			Partner p = new Partner(r.getProviderType(), r.getProviderId(), r.getProviderUserId(), null);
			earning = earning(ctx, p, r.getReference(), r.getPaymentId(), r.getAmount(), r.getEndAt());
			earning.setSource(new Earning.Source(Earning.SourceType.BOOKING, r.getId()));
			earning.setReservationId(r.getId());
		}
		r.setStatusHistory(history);

		insertPayment(ctx, n, payment, created);
		boolean fresh = insert(ctx, Collections.RESERVATIONS, SeedIds.RESERVATIONS, n, r, created);
		if (earning != null) {
			boolean written = insertEarning(ctx, n, earning, r.getEndAt());
			if (fresh && !ctx.dryRun() && r.getOfferingType() == OfferingType.EXPERIENCE) {
				mongo.getCollection(Collections.EXPERIENCES)
					.updateOne(new Document("_id", new ObjectId(r.getOfferingId())),
							new Document("$inc", new Document("bookingsCount", 1).append("version", 1L)));
			}
			if (!written) {
				return null; // an earlier run did, and paid it out if it could
			}
		}
		return earning;
	}

	// ── Money ────────────────────────────────────────────────────────────────

	/** Same rule as EarningService: the commission rounded half up, held some days after {@code end}. */
	private Earning earning(SeedContext ctx, Partner p, String reference, String paymentId, long gross, Instant end) {
		Earning e = new Earning();
		e.setBeneficiaryType(p.type());
		e.setBeneficiaryId(p.id());
		e.setBeneficiaryUserId(p.userId());
		e.setReference(reference);
		e.setPaymentId(paymentId);
		e.setCurrency(CURRENCY);
		e.setCommissionPercent(commissionPercent);
		long commission = BigDecimal.valueOf(gross).multiply(commissionPercent)
			.divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP).longValueExact();
		e.setGross(gross);
		e.setCommission(commission);
		e.setNet(gross - commission);
		e.setHoldUntil(end.plus(hold));
		Instant now = ctx.now().toInstant();
		if (!e.getHoldUntil().isAfter(now)) {
			e.setStatus(EarningStatus.RELEASED);
			e.setReleasedAt(e.getHoldUntil());
		}
		Instant payday = payday(now);
		if (e.getStatus() == EarningStatus.RELEASED && e.getHoldUntil().isBefore(payday) && account(p) != null) {
			e.setStatus(EarningStatus.PAID);
			e.setPaidAt(payday.plus(Duration.ofDays(1)));
			e.setPayoutId(id(SeedIds.PAYOUTS, payoutNumber(p)));
		}
		return e;
	}

	/** One transfer, already sent, of what this run earned and released by then. */
	private void payOut(SeedContext ctx, Partner p, List<Earning> earned) {
		List<Earning> paid = earned.stream().filter(e -> e.getStatus() == EarningStatus.PAID).toList();
		Document account = account(p);
		if (paid.isEmpty() || account == null) {
			return;
		}
		int n = payoutNumber(p);
		Instant payday = payday(ctx.now().toInstant());
		Payout out = new Payout();
		out.setReference(reference("MS-P-", n));
		out.setBeneficiaryType(p.type());
		out.setBeneficiaryId(p.id());
		out.setBeneficiaryUserId(p.userId());
		out.setEarningIds(paid.stream().map(e -> id(SeedIds.EARNINGS, number(sourceId(e)))).toList());
		out.setAmount(paid.stream().mapToLong(Earning::getNet).sum());
		out.setCurrency(CURRENCY);
		out.setAccount(new Payout.Account(account.getString("holderName"), account.getString("bankName"),
				account.getString("ribEncrypted"), account.getString("ribLast4")));
		out.setStatus(PayoutStatus.PAID);
		out.setBankReference("VIR-DEMO-" + n);
		out.setPaidAt(payday.plus(Duration.ofDays(1)));
		insert(ctx, Collections.PAYOUTS, SeedIds.PAYOUTS, n, out, payday);
	}

	/** An earning and its booking or order have the same number. */
	private static String sourceId(Earning e) {
		return e.getReservationId() == null ? e.getOrderId() : e.getReservationId();
	}

	private static Instant payday(Instant now) {
		return now.minus(Duration.ofDays(20));
	}

	private static int payoutNumber(Partner p) {
		return (p.type() == ProviderType.GUIDE ? 100_000 : 300_000) + number(p.id());
	}

	private Document account(Partner p) {
		return mongo.getCollection(Collections.PAYOUT_ACCOUNTS)
			.find(new Document("beneficiaryType", p.type().name()).append("beneficiaryId", new ObjectId(p.id())))
			.first();
	}

	// ── Reviews ──────────────────────────────────────────────────────────────

	private void review(SeedContext ctx, int n, Partner p, Client client, Opinion opinion, Instant at) {
		Review r = new Review(client.getId(), client.getUserId(), p.type(), p.id(), p.userId());
		r.setRating(opinion.rating());
		r.setComment(opinion.comment());
		insert(ctx, Collections.REVIEWS, SeedIds.REVIEWS, n, r, at);
	}

	/** The rating shown on the profile, from every visible review, as ReviewService computes it. */
	private void rate(SeedContext ctx, Partner p) {
		if (ctx.dryRun()) {
			return;
		}
		int count = 0;
		int sum = 0;
		for (Document r : mongo.getCollection(Collections.REVIEWS)
			.find(new Document("targetType", p.type().name()).append("targetId", new ObjectId(p.id())).append("hiddenAt", null))) {
			count++;
			sum += r.getInteger("rating");
		}
		double average = count == 0 ? 0 : Math.round(sum * 10.0 / count) / 10.0;
		mongo.getCollection(p.collection())
			.updateOne(new Document("_id", new ObjectId(p.id())).append("ratingCount", new Document("$ne", count)),
					new Document("$set", new Document("ratingAverage", average).append("ratingCount", count))
						.append("$inc", new Document("version", 1L)));
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	private record Partner(ProviderType type, String id, String userId, String collection) {
	}

	/** The seeded documents of a group only: never those of someone who signed up. */
	private <T> List<T> seeded(Class<T> type, int group) {
		String first = SeedIds.of(group, 0).toHexString();
		String last = SeedIds.of(group, Integer.MAX_VALUE).toHexString();
		return mongo.find(Query
			.query(Criteria.where("_id")
				.gte(new ObjectId(first))
				.lte(new ObjectId(last)))
			.with(Sort.by("_id")), type);
	}

	/** One of the invented travellers; two neighbours are never the same. */
	private Client client(int k) {
		return mongo.findById(id(SeedIds.CLIENTS, FIRST_CLIENT + k % TRAVELLERS.size()), Client.class);
	}

	private static void insertPayment(SeedContext ctx, int n, Payment payment, Instant at) {
		payment.setProviderIntentId("fake_pi_seed_" + n);
		insert(ctx, Collections.PAYMENTS, SeedIds.PAYMENTS, n, payment, at);
	}

	private static boolean insertEarning(SeedContext ctx, int n, Earning earning, Instant at) {
		return insert(ctx, Collections.EARNINGS, SeedIds.EARNINGS, n, earning, at);
	}

	private static boolean insert(SeedContext ctx, String collection, int group, int n, Object model, Instant at) {
		Document doc = ctx.toDocument(model);
		doc.put("_id", SeedIds.of(group, n));
		doc.put("version", 0L);
		return ctx.insertIfAbsent(collection, doc, Date.from(at));
	}

	private static String id(int group, int n) {
		return SeedIds.of(group, n).toHexString();
	}

	/** The number a seeded id was made from. */
	private static int number(String id) {
		return (int) Long.parseLong(id.substring(8), 16);
	}

	/** Two numbers never give the same reference: the multiplier shares no factor with 30. */
	private static String reference(String prefix, int n) {
		long value = n * 15_485_863L % 729_000_000L;
		StringBuilder out = new StringBuilder(prefix);
		for (int i = 0; i < 6; i++) {
			out.append(ALPHABET.charAt((int) (value % 30)));
			value /= 30;
		}
		return out.toString();
	}

	private static Instant earliest(Instant a, Instant b) {
		return a.isBefore(b) ? a : b;
	}

	private static int orZero(Integer value) {
		return value == null ? 0 : value;
	}
}
