package ma.marocsphere.modules.payouts.services;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import ma.marocsphere.config.PaymentProperties;
import ma.marocsphere.modules.bookings.events.ReservationEvents;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.bookings.models.Reservation;
import ma.marocsphere.modules.bookings.models.ReservationStatus;
import ma.marocsphere.modules.bookings.services.ReservationService;
import ma.marocsphere.modules.payments.events.PaymentEvents;
import ma.marocsphere.modules.payments.models.Payment;
import ma.marocsphere.modules.payments.services.PaymentService;
import ma.marocsphere.modules.payouts.models.Earning;
import ma.marocsphere.modules.payouts.models.EarningStatus;
import ma.marocsphere.modules.payouts.repositories.EarningRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * The earnings ledger (ADR-002 D-8, 3.12, D-67).
 *
 * <ul>
 *   <li>A charged booking that closes (completed, no-show, or cancelled with money kept) earns
 *       its provider what the client paid and kept paid, less the booking's commission. It is
 *       {@code HELD} until {@code EARNINGS_HOLD_DAYS} after the session, then {@code RELEASED}
 *       by the hourly job.</li>
 *   <li>A refund made later lowers the earning while it is not taken by a payout (all of it:
 *       {@code REVERSED}); once taken or paid, a negative {@code ADJUSTMENT} is added instead and
 *       the next payout deducts it.</li>
 * </ul>
 *
 * Everything here is safe to run twice: one earning per booking, one adjustment per refund total.
 * A failure is logged and caught up by the hourly job (the booking itself has already moved).
 */
@Service
public class EarningService {

	private static final Logger log = LoggerFactory.getLogger(EarningService.class);

	/** The closed statuses a charged booking can earn in. */
	static final Set<ReservationStatus> EARNING = EnumSet.of(ReservationStatus.COMPLETED, ReservationStatus.NO_SHOW,
			ReservationStatus.CANCELLED);

	/** How far back the hourly job looks for a booking whose earning was missed. */
	static final Duration CATCH_UP = Duration.ofDays(3);

	private final EarningRepository earnings;
	private final MongoTemplate mongo;
	private final PaymentService payments;
	private final ReservationService reservations;
	private final PaymentProperties properties;
	private final Clock clock;

	public EarningService(EarningRepository earnings, MongoTemplate mongo, PaymentService payments,
			ReservationService reservations, PaymentProperties properties, Clock clock) {
		this.earnings = earnings;
		this.mongo = mongo;
		this.payments = payments;
		this.reservations = reservations;
		this.properties = properties;
		this.clock = clock;
	}

	// ── What bookings and payments say ───────────────────────────────────────

	@EventListener
	public void onReservationMoved(ReservationEvents.Moved event) {
		Reservation r = event.reservation();
		if (!EARNING.contains(r.getStatus())) {
			return;
		}
		try {
			recordBooking(r);
		}
		catch (RuntimeException ex) {
			log.error("could not record the earning of {} (the hourly job retries): {}", r.getReference(), ex.toString());
		}
	}

	@EventListener
	public void onPaymentRefunded(PaymentEvents.Refunded event) {
		if (event.purpose() != Payment.Purpose.BOOKING) {
			return;
		}
		try {
			refunded(event.purposeId());
		}
		catch (RuntimeException ex) {
			log.error("could not apply refund {} of payment {} to its earning: {}", event.refundId(), event.paymentId(),
					ex.toString());
		}
	}

	/**
	 * The earning of this booking, made once. Nothing when the booking is not closed, was never
	 * charged, or everything was refunded. True when this call made it.
	 */
	public boolean recordBooking(Reservation r) {
		if (!EARNING.contains(r.getStatus()) || r.getPaymentId() == null
				|| earnings.findBySourceTypeAndSourceId(Earning.SourceType.BOOKING, r.getId()).isPresent()) {
			return false;
		}
		Payment p = payments.find(r.getPaymentId()).orElse(null);
		if (p == null || !p.getStatus().isCharged()) {
			return false;
		}
		long gross = p.getAmountCaptured() - p.getAmountRefunded();
		if (gross <= 0) {
			return false;
		}
		Earning e = new Earning();
		e.setBeneficiaryType(r.getProviderType());
		e.setBeneficiaryId(r.getProviderId());
		e.setBeneficiaryUserId(r.getProviderUserId());
		e.setSource(new Earning.Source(Earning.SourceType.BOOKING, r.getId()));
		e.setReservationId(r.getId());
		e.setReference(r.getReference());
		e.setPaymentId(p.getId());
		e.setCurrency(p.getCurrency());
		e.setCommissionPercent(percent(r.getCommissionPercent(), r.getReference()));
		e.setRefunded(p.getAmountRefunded());
		amounts(e, gross);
		e.setHoldUntil(r.getEndAt().plus(Duration.ofDays(properties.earningsHoldDays())));
		try {
			earnings.insert(e);
			return true;
		}
		catch (DuplicateKeyException ex) {
			return false; // Recorded meanwhile by another call.
		}
	}

	/** Follows the payment's refunds (see the class comment). */
	void refunded(String reservationId) {
		for (int attempt = 0; attempt < 3; attempt++) {
			Earning base = earnings.findBySourceTypeAndSourceId(Earning.SourceType.BOOKING, reservationId).orElse(null);
			if (base == null) {
				return; // Not closed yet: the earning will start from the refunded total.
			}
			Payment p = payments.require(base.getPaymentId());
			long total = p.getAmountRefunded();
			long delta = total - base.getRefunded();
			if (delta <= 0) {
				return;
			}
			try {
				boolean open = base.getPayoutId() == null
						&& (base.getStatus() == EarningStatus.HELD || base.getStatus() == EarningStatus.RELEASED);
				if (open) {
					long gross = Math.max(0, p.getAmountCaptured() - total);
					amounts(base, gross);
					if (gross == 0) {
						base.setStatus(EarningStatus.REVERSED);
					}
				}
				else {
					adjust(base, delta, total);
				}
				base.setRefunded(total);
				earnings.save(base);
				return;
			}
			catch (OptimisticLockingFailureException ex) {
				// A payout or the release job changed it meanwhile: read it again.
			}
		}
		log.error("could not apply the refunds of booking {} to its earning after 3 tries", reservationId);
	}

	private void adjust(Earning base, long refund, long total) {
		Earning a = new Earning();
		a.setBeneficiaryType(base.getBeneficiaryType());
		a.setBeneficiaryId(base.getBeneficiaryId());
		a.setBeneficiaryUserId(base.getBeneficiaryUserId());
		a.setSource(new Earning.Source(Earning.SourceType.ADJUSTMENT, "refund:" + base.getPaymentId() + ":" + total));
		a.setReservationId(base.getReservationId());
		a.setReference(base.getReference());
		a.setPaymentId(base.getPaymentId());
		a.setAdjusts(base.getId());
		a.setCurrency(base.getCurrency());
		a.setCommissionPercent(base.getCommissionPercent());
		long commission = commission(refund, base.getCommissionPercent());
		a.setGross(-refund);
		a.setCommission(-commission);
		a.setNet(-(refund - commission));
		Instant now = clock.instant();
		a.setStatus(EarningStatus.RELEASED);
		a.setHoldUntil(now);
		a.setReleasedAt(now);
		try {
			earnings.insert(a);
		}
		catch (DuplicateKeyException ex) {
			// Already made.
		}
	}

	// ── Jobs ─────────────────────────────────────────────────────────────────

	/** Held earnings whose time has come can be paid out. */
	public int release(Instant now) {
		Query q = Query.query(Criteria.where("status").is(EarningStatus.HELD).and("holdUntil").lte(now));
		return (int) mongo.updateMulti(q, new Update().set("status", EarningStatus.RELEASED).set("releasedAt", now)
			.set("updatedAt", now).inc("version", 1), Earning.class).getModifiedCount();
	}

	/** Records the earnings an event missed (an error, a restart): bookings closed lately. */
	public int catchUp(Instant now) {
		int made = 0;
		for (Reservation r : reservations.closedSince(now.minus(CATCH_UP), EARNING)) {
			if (earnings.findBySourceTypeAndSourceId(Earning.SourceType.BOOKING, r.getId()).isEmpty()) {
				try {
					made += recordBooking(r) ? 1 : 0;
				}
				catch (RuntimeException ex) {
					log.error("could not record the earning of {}: {}", r.getReference(), ex.toString());
				}
			}
		}
		return made;
	}

	// ── Reading ──────────────────────────────────────────────────────────────

	public record Filter(ProviderType beneficiaryType, String beneficiaryId, EarningStatus status, String reservationId,
			String payoutId) {
	}

	public Page<Earning> page(Filter f, Pageable pageable) {
		Criteria c = new Criteria();
		if (f.beneficiaryType() != null) {
			c = c.and("beneficiaryType").is(f.beneficiaryType());
		}
		if (f.beneficiaryId() != null) {
			c = c.and("beneficiaryId").is(f.beneficiaryId());
		}
		if (f.status() != null) {
			c = c.and("status").is(f.status());
		}
		if (f.reservationId() != null) {
			c = c.and("reservationId").is(f.reservationId());
		}
		if (f.payoutId() != null) {
			c = c.and("payoutId").is(f.payoutId());
		}
		Query q = Query.query(c);
		long total = mongo.count(Query.of(q).limit(0).skip(0), Earning.class);
		return new PageImpl<>(mongo.find(q.with(pageable), Earning.class), pageable, total);
	}

	/** Released and not taken by a payout: what the next payout would pay, oldest first. */
	public List<Earning> due(ProviderType type, String beneficiaryId) {
		return mongo.find(dueQuery().addCriteria(Criteria.where("beneficiaryType").is(type)
			.and("beneficiaryId").is(beneficiaryId)).with(Sort.by("createdAt", "_id")), Earning.class);
	}

	/** Everything due, for every beneficiary (the payout run). */
	public List<Earning> allDue() {
		return mongo.find(dueQuery().with(Sort.by("createdAt", "_id")), Earning.class);
	}

	private static Query dueQuery() {
		return Query.query(Criteria.where("status").is(EarningStatus.RELEASED).and("payoutId").is(null));
	}

	/** Per currency: held, available (released, not in a payout), in a payout being made, paid. */
	public record Summary(String currency, long held, long available, long inPayout, long paid) {
	}

	public List<Summary> summary(ProviderType type, String beneficiaryId) {
		Map<String, long[]> sums = new TreeMap<>();
		Query q = Query.query(Criteria.where("beneficiaryType").is(type).and("beneficiaryId").is(beneficiaryId)
			.and("status").ne(EarningStatus.REVERSED));
		q.fields().include("currency", "status", "net", "payoutId");
		for (Earning e : mongo.find(q, Earning.class)) {
			long[] s = sums.computeIfAbsent(e.getCurrency(), k -> new long[4]);
			int slot = switch (e.getStatus()) {
				case HELD -> 0;
				case RELEASED -> e.getPayoutId() == null ? 1 : 2;
				default -> 3;
			};
			s[slot] += e.getNet();
		}
		List<Summary> out = new ArrayList<>();
		sums.forEach((currency, s) -> out.add(new Summary(currency, s[0], s[1], s[2], s[3])));
		return out;
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	private static void amounts(Earning e, long gross) {
		long commission = commission(gross, e.getCommissionPercent());
		e.setGross(gross);
		e.setCommission(commission);
		e.setNet(gross - commission);
	}

	/** Rounded half up to the centime: 5% of 101 is 5.05, so 5. */
	static long commission(long amount, BigDecimal percent) {
		return BigDecimal.valueOf(amount).multiply(percent).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
			.longValueExact();
	}

	private static BigDecimal percent(BigDecimal p, String reference) {
		if (p == null) {
			log.warn("booking {} has no commission percent: none taken", reference);
			return BigDecimal.ZERO;
		}
		return p;
	}
}
