package ma.marocsphere.modules.stats.services;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.bookings.models.ReservationStatus;
import ma.marocsphere.modules.bookings.services.SlotCalculator;
import ma.marocsphere.modules.orders.models.OrderStatus;
import ma.marocsphere.modules.payments.models.Payment;
import ma.marocsphere.modules.payouts.models.EarningStatus;
import ma.marocsphere.modules.payouts.services.Beneficiaries;
import ma.marocsphere.modules.stats.dto.MoneyDtos;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

/**
 * The platform's money over a period (P3.3, D-91), counted in the database at each call, like {@link StatsService}.
 *
 * <p>Each amount counts on the day it moved: a charge and its fee on {@code payments.capturedAt}, a refund on its own
 * day, a commission on the day its earning was recorded (the session closed, the order was delivered), a payout on the
 * day it was marked paid. So one sale may be spread over several months. A refund made before its earning is taken by a
 * payout lowers that earning in place, hence the commission of the month it was recorded in; a later one is an
 * adjustment with a day of its own.
 *
 * <p>The months are cut here, not by the database: its time zone data is not ours, and Morocco's offset changes.
 */
@Service
public class MoneyStatsService {

	/** Everything is charged in dirhams (D-39). */
	static final String CURRENCY = "MAD";

	static final ZoneId ZONE = SlotCalculator.ZONE;

	/** The current month and the 11 before it. */
	static final int DEFAULT_MONTHS = 12;

	static final int MAX_MONTHS = 36;

	static final int TOP = 10;

	private final MongoTemplate mongo;
	private final Beneficiaries beneficiaries;
	private final Clock clock;

	public MoneyStatsService(MongoTemplate mongo, Beneficiaries beneficiaries, Clock clock) {
		this.mongo = mongo;
		this.beneficiaries = beneficiaries;
		this.clock = clock;
	}

	public MoneyDtos.Money money(LocalDate from, LocalDate to) {
		Instant now = clock.instant();
		Period period = Period.of(from, to, now.atZone(ZONE).toLocalDate());
		List<MoneyDtos.Month> months = months(period);
		return new MoneyDtos.Money(now, period.from(), period.to(), ZONE.getId(), CURRENCY,
				months.stream().map(MoneyDtos.Month::figures).reduce(MoneyDtos.Figures.NONE, MoneyDtos.Figures::plus),
				months, owed(), byStatus(Collections.ORDERS, period, names(OrderStatus.values())),
				byStatus(Collections.RESERVATIONS, period, names(ReservationStatus.values())),
				top(ProviderType.ARTISAN, period), top(ProviderType.GUIDE, period));
	}

	/**
	 * Both days included. {@code starts}: when each month begins, the first one with the period, then the end of the
	 * period: one more than there are months.
	 */
	record Period(LocalDate from, LocalDate to, List<Date> starts) {

		static Period of(LocalDate from, LocalDate to, LocalDate today) {
			LocalDate last = to == null ? today : to;
			// Before any arithmetic: a far year fits neither a date nor the database.
			requireNearYear("to", last);
			LocalDate first = from == null ? YearMonth.from(last).minusMonths(DEFAULT_MONTHS - 1).atDay(1) : from;
			requireNearYear("from", first);
			if (last.isBefore(first)) {
				throw UserService.invalidField("to", "to must not be before from");
			}
			if (ChronoUnit.MONTHS.between(YearMonth.from(first), YearMonth.from(last)) >= MAX_MONTHS) {
				throw UserService.invalidField("to", "At most " + MAX_MONTHS + " months at once");
			}
			List<Date> starts = new ArrayList<>();
			for (LocalDate d = first; !d.isAfter(last); d = YearMonth.from(d).plusMonths(1).atDay(1)) {
				starts.add(startOf(d));
			}
			starts.add(startOf(last.plusDays(1)));
			return new Period(first, last, starts);
		}

		private static void requireNearYear(String field, LocalDate d) {
			if (d.getYear() < 2000 || d.getYear() > 2100) {
				throw UserService.invalidField(field, field + " must be between 2000 and 2100");
			}
		}

		private static Date startOf(LocalDate d) {
			return Date.from(d.atStartOfDay(ZONE).toInstant());
		}

		Document range() {
			return new Document("$gte", starts.getFirst()).append("$lt", starts.getLast());
		}
	}

	private List<MoneyDtos.Month> months(Period period) {
		Document charged = new Document("currency", CURRENCY).append("capturedAt", period.range());
		Map<Date, Document> charges = perMonth(Collections.PAYMENTS, period, "$capturedAt",
				List.of(match(charged), set("rate", rate()), set("feeInDirhams", feeInDirhams())),
				new Document("payments", sum(1)).append("charged", sum("$amountCaptured"))
					.append("fees", sum("$feeInDirhams"))
					.append("withoutFee", sum(when(new Document("$eq", Arrays.asList("$feeInDirhams", null)), 1, 0))));
		Map<Date, Document> shipping = perMonth(Collections.PAYMENTS, period, "$capturedAt",
				List.of(match(new Document(charged).append("purpose", Payment.Purpose.ORDER.name())),
						new Document("$lookup", new Document("from", Collections.ORDERS).append("localField", "purposeId")
							.append("foreignField", "checkoutId")
							.append("as", "orders"))),
				new Document("shipping", sum(new Document("$sum", "$orders.shippingFee"))));
		Map<Date, Document> refunds = perMonth(Collections.PAYMENTS, period, "$refunds.at",
				List.of(match(new Document("currency", CURRENCY).append("refunds",
						new Document("$elemMatch", new Document("at", period.range())))),
						new Document("$unwind", "$refunds"), match(new Document("refunds.at", period.range()))),
				new Document("refunded", sum("$refunds.amount")));
		Map<Date, Document> commissions = perMonth(Collections.EARNINGS, period, "$createdAt",
				List.of(match(new Document("currency", CURRENCY).append("createdAt", period.range()))),
				new Document("commission", sum("$commission")));
		Map<Date, Document> paid = perMonth(Collections.EARNINGS, period, "$paidAt",
				List.of(match(new Document("currency", CURRENCY).append("paidAt", period.range())
					.append("status", EarningStatus.PAID.name()))),
				new Document("paidOut", sum("$net")));

		List<MoneyDtos.Month> out = new ArrayList<>();
		YearMonth month = YearMonth.from(period.from());
		for (Date start : period.starts().subList(0, period.starts().size() - 1)) {
			long commission = number(commissions, start, "commission");
			long fees = number(charges, start, "fees");
			out.add(new MoneyDtos.Month(month.toString(), new MoneyDtos.Figures(number(charges, start, "payments"),
					number(charges, start, "charged"), number(shipping, start, "shipping"),
					number(refunds, start, "refunded"), commission, fees, number(charges, start, "withoutFee"),
					commission - fees, number(paid, start, "paidOut"))));
			month = month.plusMonths(1);
		}
		return out;
	}

	/**
	 * What one centime charged became in the fee's currency: 1 for a fee in dirhams, else the rate the payment service
	 * converted the charge at; null when it gave none.
	 */
	private static Document rate() {
		return when(new Document("$eq", List.of("$fee.currency", "$currency")), 1,
				new Document("$convert", new Document("input", "$fee.exchangeRate").append("to", "decimal")
					.append("onError", null)
					.append("onNull", null)));
	}

	/** Rounded half up to the centime; null when the fee is not known. */
	private static Document feeInDirhams() {
		Document exact = new Document("$divide", List.of(new Document("$toDecimal", "$fee.amount"), "$rate"));
		return when(new Document("$gt", List.of("$rate", 0)),
				new Document("$floor", new Document("$add", List.of(exact, 0.5))), null);
	}

	private MoneyDtos.Owed owed() {
		long held = 0;
		long available = 0;
		long inPayout = 0;
		for (Document d : aggregate(Collections.EARNINGS, List.of(
				match(new Document("status",
						new Document("$in", List.of(EarningStatus.HELD.name(), EarningStatus.RELEASED.name())))
					.append("currency", CURRENCY)),
				new Document("$group", new Document("_id", new Document("status", "$status").append("taken",
						new Document("$gt", Arrays.asList("$payoutId", null))))
					.append("net", sum("$net")))))) {
			Document id = d.get("_id", Document.class);
			long net = number(d.get("net"));
			if (EarningStatus.HELD.name().equals(id.getString("status"))) {
				held += net;
			}
			else if (id.getBoolean("taken", false)) {
				inPayout += net;
			}
			else {
				available += net;
			}
		}
		return new MoneyDtos.Owed(held, available, inPayout);
	}

	/** The search names every status so that it can read the bookings' index on status and date. */
	private MoneyDtos.ByStatus byStatus(String collection, Period period, List<String> statuses) {
		Map<String, Long> byStatus = new LinkedHashMap<>();
		statuses.forEach(s -> byStatus.put(s, 0L));
		long total = 0;
		for (Document d : aggregate(collection,
				List.of(match(new Document("status", new Document("$in", statuses)).append("createdAt", period.range())),
						new Document("$group", new Document("_id", "$status").append("n", sum(1)))))) {
			long n = number(d.get("n"));
			total += n;
			byStatus.put(d.getString("_id"), n);
		}
		return new MoneyDtos.ByStatus(total, byStatus);
	}

	/** A sale and the refunds made after its payout are put together first: given back in full, it is no sale. */
	private List<MoneyDtos.Seller> top(ProviderType type, Period period) {
		List<Document> rows = aggregate(Collections.EARNINGS, List.of(
				match(new Document("beneficiaryType", type.name()).append("currency", CURRENCY)
					.append("createdAt", period.range())),
				new Document("$group",
						new Document("_id", new Document("seller", "$beneficiaryId").append("sale",
								new Document("$ifNull", List.of("$adjusts", "$_id"))))
							.append("userId", new Document("$first", "$beneficiaryUserId"))
							.append("gross", sum("$gross"))
							.append("commission", sum("$commission"))),
				new Document("$group", new Document("_id", "$_id.seller")
					.append("userId", new Document("$first", "$userId"))
					.append("count", sum(when(new Document("$gt", List.of("$gross", 0)), 1, 0)))
					.append("sales", sum("$gross"))
					.append("commission", sum("$commission"))),
				match(new Document("sales", new Document("$gt", 0))),
				new Document("$sort", new Document("sales", -1).append("_id", 1)), new Document("$limit", TOP)));
		Map<String, String> names = beneficiaries.names(rows.stream().map(d -> String.valueOf(d.get("userId"))).toList());
		return rows.stream()
			.map(d -> new MoneyDtos.Seller(String.valueOf(d.get("_id")), names.get(String.valueOf(d.get("userId"))),
					number(d.get("count")), number(d.get("sales")), number(d.get("commission"))))
			.toList();
	}

	// ── Pipelines ────────────────────────────────────────────────────────────

	/** {@code sums} over what {@code stages} leave, by the month {@code date} falls in (its start is the key). */
	private Map<Date, Document> perMonth(String collection, Period period, String date, List<Document> stages,
			Document sums) {
		List<Document> pipeline = new ArrayList<>(stages);
		pipeline.add(new Document("$bucket",
				new Document("groupBy", date).append("boundaries", period.starts()).append("output", sums)));
		Map<Date, Document> out = new HashMap<>();
		aggregate(collection, pipeline).forEach(d -> out.put(d.getDate("_id"), d));
		return out;
	}

	private List<Document> aggregate(String collection, List<Document> pipeline) {
		return mongo.getCollection(collection).aggregate(pipeline).into(new ArrayList<>());
	}

	private static Document match(Document filter) {
		return new Document("$match", filter);
	}

	private static Document set(String field, Document value) {
		return new Document("$set", new Document(field, value));
	}

	private static Document sum(Object value) {
		return new Document("$sum", value);
	}

	private static Document when(Object condition, Object then, Object otherwise) {
		return new Document("$cond", Arrays.asList(condition, then, otherwise));
	}

	private static List<String> names(Enum<?>[] values) {
		return Arrays.stream(values).map(Enum::name).toList();
	}

	private static long number(Map<Date, Document> perMonth, Date start, String field) {
		Document d = perMonth.get(start);
		return d == null ? 0L : number(d.get(field));
	}

	private static long number(Object n) {
		return n instanceof Number num ? num.longValue() : 0L;
	}
}
