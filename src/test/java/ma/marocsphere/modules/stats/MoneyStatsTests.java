package ma.marocsphere.modules.stats;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToLongFunction;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.seed.SeedRunner;
import ma.marocsphere.modules.bookings.models.Reservation;
import ma.marocsphere.modules.orders.OrderApiTest;
import ma.marocsphere.modules.orders.models.Order;
import ma.marocsphere.modules.payments.models.Payment;
import ma.marocsphere.modules.payments.webhooks.StripeEventHandler;
import ma.marocsphere.modules.payouts.models.Earning;
import ma.marocsphere.modules.payouts.models.EarningStatus;
import ma.marocsphere.modules.payouts.services.EarningService;
import ma.marocsphere.modules.users.models.User;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

/** {@code GET /api/admin/stats/money} (P3.3, D-91): the platform's money over a period. */
class MoneyStatsTests extends OrderApiTest {

	static final String MONEY = "/api/admin/stats/money";

	static final ZoneId ZONE = ZoneId.of("Africa/Casablanca");

	@Autowired
	SeedRunner seed;

	@Autowired
	EarningService earningService;

	@Autowired
	StripeEventHandler stripeEvents;

	User admin;

	@BeforeEach
	void staff() {
		admin = user(Role.ADMIN);
	}

	// ── A month against the collections, on the seed ─────────────────────────

	User seeded(String name) {
		return users.findByEmail(name + "@marocsphere.test").orElseThrow();
	}

	/** Booked by a seeded client in the first free session, paid and accepted. Returns the booking's id. */
	String booked(User who, String type, String offering, User provider, String space) throws Exception {
		LocalDate from = LocalDate.now(ZONE).plusDays(3);
		String start = read(getAs(null, "/api/public/offerings/" + type + "/" + offering + "/slots?from=" + from + "&to="
				+ from.plusDays(9)).andExpect(status().isOk()), "$.data.slots[0].startAt");
		ResultActions created = postAs(who, "/api/client/reservations", """
				{"offeringType":"%s","offeringId":"%s","startAt":"%s","participants":2}""".formatted(type, offering, start))
			.andExpect(status().isCreated());
		pay(read(created, "$.data.payment.clientSecret"), "SUCCEEDED");
		String id = read(created, "$.data.reservation.id");
		postAs(provider, "/api/" + space + "/reservations/" + id + "/accept", null).andExpect(status().isOk());
		return id;
	}

	/** The session took place an hour ago: completed by its provider. */
	void complete(String id, User provider, String space) throws Exception {
		Instant end = Instant.now().minus(Duration.ofHours(1));
		mongo.updateFirst(Query.query(Criteria.where("_id").is(id)),
				new Update().set("startAt", end.minus(Duration.ofHours(2))).set("endAt", end), Reservation.class);
		postAs(provider, "/api/" + space + "/reservations/" + id + "/complete", null).andExpect(status().isOk());
	}

	void refund(String bookingId, long amount) throws Exception {
		postAs(admin, "/api/admin/reservations/" + bookingId + "/refund",
				"{\"amount\":" + amount + ",\"reason\":\"Late start\"}")
			.andExpect(status().isOk());
	}

	Payment paymentOf(String bookingId) {
		return mongo.findById(mongo.findById(bookingId, Reservation.class).getPaymentId(), Payment.class);
	}

	static <T> long sum(List<T> list, ToLongFunction<T> amount) {
		return list.stream().mapToLong(amount).sum();
	}

	static boolean in(YearMonth month, Instant at) {
		return at != null && YearMonth.from(at.atZone(ZONE)).equals(month);
	}

	@Test
	void theFiguresOfEachMonthAreThoseOfThePaymentsAndEarnings() throws Exception {
		assertThat(seed.run(false, "seed-password-for-tests").ok()).isTrue();
		User artisan1 = seeded("artisan1");
		User guide1 = seeded("guide1");

		// Two orders in one payment, one of them delivered; a workshop and an experience completed; one booking to come.
		List<Order> bought = paidOrders();
		deliver(ship(potterOrder(bought)));
		String workshop = booked(seeded("client1"), "WORKSHOP", "5eed00090000000000000001", artisan1, "artisan");
		complete(workshop, artisan1, "artisan");
		String experience = booked(seeded("client2"), "EXPERIENCE", "5eed000a0000000000000001", guide1, "guide");
		complete(experience, guide1, "guide");
		booked(seeded("client2"), "WORKSHOP", "5eed00090000000000000005", seeded("artisan3"), "artisan");

		// A refund that lowers the earning, then one after the payout was marked paid: an adjustment.
		refund(experience, 5_000);
		earningService.release(Instant.now().plus(Duration.ofDays(30)));
		User superAdmin = seeded("superadmin");
		String payout = read(postAs(superAdmin, "/api/admin/payouts",
				"{\"beneficiaryType\":\"ARTISAN\",\"beneficiaryId\":\"5eed00030000000000000001\"}")
			.andExpect(status().isCreated()), "$.data.id");
		postAs(superAdmin, "/api/admin/payouts/" + payout + "/mark-paid", "{\"bankReference\":\"VIR-1\"}")
			.andExpect(status().isOk());
		refund(workshop, 10_000);

		// Fees as Stripe reports them, in dirhams and in Hong Kong dollars; and one charge moved to last month.
		Payment inDirhams = paymentOf(workshop);
		inDirhams.setFee(new Payment.Fee(1_290, "MAD", null));
		mongo.save(inDirhams);
		Payment converted = paymentOf(experience);
		converted.setFee(new Payment.Fee(1_248, "HKD", new BigDecimal("0.78")));
		converted.setCapturedAt(converted.getCapturedAt().atZone(ZONE).minusMonths(1).toInstant());
		mongo.save(converted);
		Map<String, Long> feeOf = Map.of(inDirhams.getId(), 1_290L, converted.getId(), 1_600L);

		ResultActions r = getAs(seeded("data"), MONEY).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.currency").value("MAD"))
			.andExpect(jsonPath("$.data.timezone").value("Africa/Casablanca"))
			.andExpect(jsonPath("$.data.months").value(hasSize(12)));

		List<Payment> charged = mongo.findAll(Payment.class).stream().filter(p -> p.getCapturedAt() != null).toList();
		List<Earning> earnings = mongo.findAll(Earning.class);
		List<Order> allOrders = mongo.findAll(Order.class);
		assertThat(charged).hasSize(4);
		assertThat(earnings).as("two bookings, one order, one adjustment").hasSize(4);

		List<Map<String, Object>> months = read(r, "$.data.months");
		int withMoney = 0;
		for (Map<String, Object> m : months) {
			YearMonth month = YearMonth.parse((String) m.get("month"));
			List<Payment> ofMonth = charged.stream().filter(p -> in(month, p.getCapturedAt())).toList();
			List<Payment.Refund> refunds = charged.stream()
				.flatMap(p -> p.getRefunds().stream())
				.filter(x -> in(month, x.at()))
				.toList();
			long commission = sum(earnings.stream().filter(e -> in(month, e.getCreatedAt())).toList(), Earning::getCommission);
			long fees = sum(ofMonth, p -> feeOf.getOrDefault(p.getId(), 0L));
			long shipping = sum(allOrders.stream()
				.filter(o -> ofMonth.stream().anyMatch(p -> p.getPurposeId().equals(o.getCheckoutId())))
				.toList(), Order::getShippingFee);
			assertThat(figures(m)).as(month.toString())
				.containsEntry("payments", (long) ofMonth.size())
				.containsEntry("charged", sum(ofMonth, Payment::getAmountCaptured))
				.containsEntry("shipping", shipping)
				.containsEntry("refunded", sum(refunds, Payment.Refund::amount))
				.containsEntry("commission", commission)
				.containsEntry("fees", fees)
				.containsEntry("paymentsWithoutFee", ofMonth.stream().filter(p -> !feeOf.containsKey(p.getId())).count())
				.containsEntry("net", commission - fees)
				.containsEntry("paidOut", sum(earnings.stream()
					.filter(e -> e.getStatus() == EarningStatus.PAID && in(month, e.getPaidAt()))
					.toList(), Earning::getNet));
			withMoney += ofMonth.isEmpty() ? 0 : 1;
		}
		assertThat(withMoney).isEqualTo(2);

		// The totals, from what was sold: 2 workshops × 450, an experience, a workshop × 600, tajines, a bag, shipping.
		long shippingPaid = sum(bought, Order::getShippingFee);
		assertThat(shippingPaid).isPositive();
		r.andExpect(jsonPath("$.data.totals.charged").value((int) sum(charged, Payment::getAmount)))
			.andExpect(jsonPath("$.data.totals.shipping").value((int) shippingPaid))
			.andExpect(jsonPath("$.data.totals.refunded").value(15_000))
			.andExpect(jsonPath("$.data.totals.fees").value(2_890))
			.andExpect(jsonPath("$.data.totals.paymentsWithoutFee").value(2))
			.andExpect(jsonPath("$.data.totals.paidOut").value(85_500));

		// Owed: the potter's order and the guide's experience, less the refund of what the artisan was already paid.
		List<Earning> due = earnings.stream().filter(e -> e.getStatus() == EarningStatus.RELEASED).toList();
		assertThat(due).hasSize(3);
		r.andExpect(jsonPath("$.data.owed.held").value(0))
			.andExpect(jsonPath("$.data.owed.inPayout").value(0))
			.andExpect(jsonPath("$.data.owed.available").value((int) sum(due, Earning::getNet)));

		r.andExpect(jsonPath("$.data.orders.total").value(2))
			.andExpect(jsonPath("$.data.orders.byStatus.DELIVERED").value(1))
			.andExpect(jsonPath("$.data.orders.byStatus.TO_SHIP").value(1))
			.andExpect(jsonPath("$.data.orders.byStatus.RETURNED").value(0))
			.andExpect(jsonPath("$.data.bookings.byStatus.CONFIRMED").isNumber())
			.andExpect(jsonPath("$.data.bookings.byStatus.COMPLETED").isNumber());

		// 90 000 less 10 000 refunded after the payout, before the 70 000 of the tajines.
		r.andExpect(jsonPath("$.data.topArtisans[*].id").value(contains("5eed00030000000000000001", potterId)))
			.andExpect(jsonPath("$.data.topArtisans[0].name").value("Fatima Zahra"))
			.andExpect(jsonPath("$.data.topArtisans[0].count").value(1))
			.andExpect(jsonPath("$.data.topArtisans[0].sales").value(80_000))
			.andExpect(jsonPath("$.data.topArtisans[0].commission").value(4_000))
			.andExpect(jsonPath("$.data.topArtisans[1].sales").value(70_000))
			.andExpect(jsonPath("$.data.topGuides[*].id").value(contains("5eed00040000000000000001")));
	}

	@SuppressWarnings("unchecked")
	static Map<String, Long> figures(Map<String, Object> month) {
		Map<String, Long> out = new HashMap<>();
		((Map<String, Object>) month.get("figures")).forEach((k, v) -> out.put(k, ((Number) v).longValue()));
		return out;
	}

	// ── The day a charge counts on ───────────────────────────────────────────

	@Test
	void aPaymentRemembersWhenItWasCharged() throws Exception {
		Instant before = Instant.now().minusMillis(1);
		Payment paid = payments.require(paidOrders().getFirst().getPaymentId());
		assertThat(paid.getCapturedAt()).isBetween(before, Instant.now().plusMillis(1));
		getAs(admin, "/api/admin/payments/" + paid.getId()).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.capturedAt").value(paid.getCapturedAt().toString()));

		add(client, tajine, 1);
		Checkout unpaid = checkout(client, quote(client, home));
		pay(unpaid.secret(), "FAILED");
		Payment declined = payments.findByPurpose(Payment.Purpose.ORDER, unpaid.id()).orElseThrow();
		assertThat(declined.getCapturedAt()).isNull();
	}

	void stripeSays(String type, Instant at, String object) {
		stripeEvents.handle(JsonMapper.shared().readTree("{\"type\":\"%s\",\"created\":%d,\"data\":{\"object\":%s}}"
			.formatted(type, at.getEpochSecond(), object)));
	}

	@Test
	void whatStripeTellsLateKeepsItsOwnDay() throws Exception {
		add(client, tajine, 1);
		Checkout c = checkout(client, quote(client, home));
		String intent = payments.findByPurpose(Payment.Purpose.ORDER, c.id()).orElseThrow().getProviderIntentId();
		Instant charged = Instant.parse("2026-03-31T10:00:00Z");
		Instant refunded = Instant.parse("2026-04-30T10:00:00Z");
		stripeSays("payment_intent.succeeded", charged, "{\"id\":\"%s\"}".formatted(intent));
		stripeSays("charge.refunded", refunded,
				"{\"id\":\"ch_1\",\"payment_intent\":\"%s\",\"amount_refunded\":1000}".formatted(intent));
		Payment p = payments.findByPurpose(Payment.Purpose.ORDER, c.id()).orElseThrow();
		assertThat(p.getCapturedAt()).isEqualTo(charged);
		assertThat(p.getRefunds()).extracting(Payment.Refund::at).containsExactly(refunded);
		getAs(admin, MONEY + "?from=2026-03-01&to=2026-04-30").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.months[*].figures.payments").value(contains(1, 0)))
			.andExpect(jsonPath("$.data.months[*].figures.refunded").value(contains(0, 1_000)));
	}

	// ── Documents written by hand: dates and amounts chosen ──────────────────

	static Date at(String local) {
		return Date.from(LocalDateTime.parse(local).atZone(ZONE).toInstant());
	}

	Document payment(String capturedAt, long amount, Document fee, Document... refunds) {
		Document d = new Document("purpose", "BOOKING").append("purposeId", new ObjectId())
			.append("providerIntentId", new ObjectId().toHexString())
			.append("currency", "MAD")
			.append("status", "CAPTURED")
			.append("amount", amount)
			.append("amountCaptured", amount)
			.append("capturedAt", at(capturedAt))
			.append("createdAt", at(capturedAt))
			.append("refunds", List.of(refunds));
		if (fee != null) {
			d.append("fee", fee);
		}
		mongo.getCollection(Collections.PAYMENTS).insertOne(d);
		return d;
	}

	static Document refundOf(String at, long amount) {
		return new Document("_id", "re").append("amount", amount).append("at", at(at));
	}

	Document earning(String type, ObjectId beneficiary, String createdAt, long gross, String status) {
		Document d = new Document("beneficiaryType", type).append("beneficiaryId", beneficiary)
			.append("beneficiaryUserId", new ObjectId())
			.append("source", new Document("type", gross < 0 ? "ADJUSTMENT" : "BOOKING").append("_id",
					new ObjectId().toHexString()))
			.append("currency", "MAD")
			.append("gross", gross)
			.append("commission", gross / 20)
			.append("net", gross - gross / 20)
			.append("status", status)
			.append("createdAt", at(createdAt));
		mongo.getCollection(Collections.EARNINGS).insertOne(d);
		return d;
	}

	@Test
	void aPeriodHoldsItsFirstAndItsLastDayInMoroccanTime() throws Exception {
		payment("2026-02-09T23:59:59.999", 1, null);
		payment("2026-02-10T00:00:00", 10, null);
		payment("2026-02-28T23:59:59.999", 100, null);
		payment("2026-03-01T00:00:00", 1_000, null, refundOf("2026-04-15T23:59:59.999", 30), refundOf("2026-04-16T00:00:00", 7));
		payment("2026-04-15T23:59:59.999", 10_000, null);
		payment("2026-04-16T00:00:00", 100_000, null);
		getAs(admin, MONEY + "?from=2026-02-10&to=2026-04-15").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.from").value("2026-02-10"))
			.andExpect(jsonPath("$.data.to").value("2026-04-15"))
			.andExpect(jsonPath("$.data.months[*].month").value(contains("2026-02", "2026-03", "2026-04")))
			.andExpect(jsonPath("$.data.months[*].figures.charged").value(contains(110, 1_000, 10_000)))
			.andExpect(jsonPath("$.data.months[*].figures.refunded").value(contains(0, 0, 30)))
			.andExpect(jsonPath("$.data.totals.charged").value(11_110))
			.andExpect(jsonPath("$.data.totals.payments").value(4));
		getAs(admin, MONEY + "?from=2026-02-10&to=2026-02-10").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.months").value(hasSize(1)))
			.andExpect(jsonPath("$.data.totals.charged").value(10));
	}

	@Test
	void aFeeIsTurnedIntoDirhamsAndAnUnknownOneIsCounted() throws Exception {
		payment("2026-03-05T12:00", 40_000, new Document("amount", 1_290L).append("currency", "MAD"));
		payment("2026-03-05T12:00", 40_000, new Document("amount", 1_248L).append("currency", "HKD").append("exchangeRate", "0.78"));
		payment("2026-03-05T12:00", 40_000, new Document("amount", 1L).append("currency", "HKD").append("exchangeRate", "2"));
		payment("2026-03-05T12:00", 40_000, new Document("amount", 900L).append("currency", "HKD"));
		payment("2026-03-05T12:00", 40_000, new Document("amount", 900L).append("currency", "HKD").append("exchangeRate", "0"));
		payment("2026-03-05T12:00", 40_000, null);
		earning("GUIDE", new ObjectId(), "2026-03-09T12:00", 20_000, "HELD");
		getAs(admin, MONEY + "?from=2026-03-01&to=2026-03-31").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totals.fees").value(1_290 + 1_600 + 1))
			.andExpect(jsonPath("$.data.totals.paymentsWithoutFee").value(3))
			.andExpect(jsonPath("$.data.totals.commission").value(1_000))
			.andExpect(jsonPath("$.data.totals.net").value(1_000 - 2_891));
	}

	@Test
	void whatIsOwedIsTheStateOfNowAndWhatWasPaidHasItsDay() throws Exception {
		ObjectId guide = new ObjectId();
		earning("GUIDE", guide, "2025-01-05T12:00", 10_000, "HELD");
		earning("GUIDE", guide, "2025-01-05T12:00", 20_000, "RELEASED");
		Document taken = earning("GUIDE", guide, "2025-01-05T12:00", 40_000, "RELEASED");
		Document paid = earning("GUIDE", guide, "2025-01-05T12:00", 80_000, "PAID");
		earning("GUIDE", guide, "2025-01-05T12:00", 0, "REVERSED");
		mongo.getCollection(Collections.EARNINGS).updateOne(new Document("_id", taken.get("_id")),
				new Document("$set", new Document("payoutId", new ObjectId())));
		mongo.getCollection(Collections.EARNINGS).updateOne(new Document("_id", paid.get("_id")),
				new Document("$set", new Document("payoutId", new ObjectId()).append("paidAt", at("2026-03-15T09:00"))));
		getAs(admin, MONEY + "?from=2026-03-01&to=2026-03-31").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.owed.held").value(9_500))
			.andExpect(jsonPath("$.data.owed.available").value(19_000))
			.andExpect(jsonPath("$.data.owed.inPayout").value(38_000))
			.andExpect(jsonPath("$.data.totals.paidOut").value(76_000))
			.andExpect(jsonPath("$.data.totals.commission").value(0))
			.andExpect(jsonPath("$.data.topGuides").isEmpty());
	}

	@Test
	void theBestSellersAreTenAndNobodyWithNothingLeft() throws Exception {
		List<String> expected = new ArrayList<>();
		for (int i = 12; i >= 1; i--) {
			ObjectId id = new ObjectId();
			earning("ARTISAN", id, "2026-03-05T12:00", i * 1_000L, "PAID");
			if (expected.size() < 10) {
				expected.add(id.toHexString());
			}
		}
		ObjectId allGivenBack = new ObjectId();
		earning("GUIDE", allGivenBack, "2026-03-05T12:00", 5_000, "PAID");
		earning("GUIDE", allGivenBack, "2026-03-20T12:00", -5_000, "RELEASED");
		ResultActions r = getAs(admin, MONEY + "?from=2026-03-01&to=2026-03-31").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.topArtisans[0].count").value(1))
			.andExpect(jsonPath("$.data.topArtisans[0].name").value(nullValue()))
			.andExpect(jsonPath("$.data.topGuides").isEmpty());
		assertThat(MoneyStatsTests.<List<String>>read(r, "$.data.topArtisans[*].id")).isEqualTo(expected);
	}

	@Test
	void aSaleGivenBackAfterItsPayoutIsNotCounted() throws Exception {
		ObjectId guide = new ObjectId();
		earning("GUIDE", guide, "2026-03-05T12:00", 50_000, "PAID");
		Document givenBack = earning("GUIDE", guide, "2026-03-06T12:00", 100_000, "PAID");
		adjust(earning("GUIDE", guide, "2026-03-20T12:00", -100_000, "RELEASED"), givenBack);
		Document before = earning("GUIDE", guide, "2026-02-06T12:00", 30_000, "PAID");
		adjust(earning("GUIDE", guide, "2026-03-21T12:00", -10_000, "RELEASED"), before);
		getAs(admin, MONEY + "?from=2026-03-01&to=2026-03-31").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.topGuides").value(hasSize(1)))
			.andExpect(jsonPath("$.data.topGuides[0].count").value(1))
			.andExpect(jsonPath("$.data.topGuides[0].sales").value(40_000))
			.andExpect(jsonPath("$.data.topGuides[0].commission").value(2_000));
	}

	void adjust(Document adjustment, Document sale) {
		mongo.getCollection(Collections.EARNINGS).updateOne(new Document("_id", adjustment.get("_id")),
				new Document("$set", new Document("adjusts", sale.get("_id"))));
	}

	// ── The period, and who may ask ──────────────────────────────────────────

	@Test
	void withoutDatesItIsThisMonthAndTheElevenBefore() throws Exception {
		LocalDate today = LocalDate.now(ZONE);
		getAs(admin, MONEY).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.from").value(today.withDayOfMonth(1).minusMonths(11).toString()))
			.andExpect(jsonPath("$.data.to").value(today.toString()))
			.andExpect(jsonPath("$.data.months").value(hasSize(12)))
			.andExpect(jsonPath("$.data.totals.charged").value(0))
			.andExpect(jsonPath("$.data.orders.byStatus.DELIVERED").value(0));
		getAs(admin, MONEY + "?to=2026-03-15").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.from").value("2025-04-01"));
		getAs(admin, MONEY + "?from=2024-01-31&to=2026-12-01").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.months").value(hasSize(36)));
	}

	@ParameterizedTest
	@CsvSource({ "from=2026-03-02&to=2026-03-01, to", "from=2023-12-31&to=2026-12-01, to",
			"from=%2B999999999-01-01&to=%2B999999999-12-31, to", "to=-999999999-01-01, to",
			"from=1999-12-31&to=2001-01-01, from" })
	void aWrongPeriodIsRefused(String query, String field) throws Exception {
		mvcGet(query).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.error.details.fields." + field).exists());
	}

	@Test
	void aDateThatIsNotOneIsRefused() throws Exception {
		mvcGet("from=2026-13-01").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("REQUEST_MALFORMED"));
	}

	/** The query is already encoded: a {@code +} in it must reach the API. */
	ResultActions mvcGet(String query) throws Exception {
		return call(get(URI.create(MONEY + "?" + query)), admin);
	}

	@ParameterizedTest
	@EnumSource(Role.class)
	void needsStatsView(Role role) throws Exception {
		boolean may = List.of(Role.DEVELOPER, Role.SUPER_ADMIN, Role.ADMIN, Role.ADMIN_DATA).contains(role);
		ResultActions r = getAs(user(role), MONEY).andExpect(may ? status().isOk() : status().isForbidden());
		if (role == Role.SUPPORT) {
			r.andExpect(jsonPath("$.error.details.permission").value("STATS_VIEW"));
		}
	}

	@Test
	void needsASession() throws Exception {
		getAs(null, MONEY).andExpect(status().isUnauthorized());
	}
}
