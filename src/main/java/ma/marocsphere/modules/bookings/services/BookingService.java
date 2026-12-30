package ma.marocsphere.modules.bookings.services;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import com.mongodb.MongoException;
import ma.marocsphere.config.BookingProperties;
import ma.marocsphere.config.CommerceProperties;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.bookings.dto.BookingDtos;
import ma.marocsphere.modules.bookings.models.AvailabilityRule;
import ma.marocsphere.modules.bookings.models.OfferingType;
import ma.marocsphere.modules.bookings.models.ProviderHold;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.bookings.models.Reservation;
import ma.marocsphere.modules.bookings.models.ReservationStatus;
import ma.marocsphere.modules.clients.models.Client;
import ma.marocsphere.modules.clients.services.ClientService;
import ma.marocsphere.modules.payments.models.Payment;
import ma.marocsphere.modules.payments.services.PaymentService;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Slots and new bookings (ADR-002 D-2, D-3).
 *
 * <p><b>Two bookings of one provider never overlap</b> (D-54): a provider gives one session at a
 * time, whatever they offer. Each booking runs in a MongoDB transaction that first writes the
 * provider's document in {@code provider_locks}, then reads the provider's active bookings at that
 * time, then inserts. Two such transactions for the same provider cannot both commit: the second
 * hits a write conflict, is retried, and then sees the first booking. Only bookings sharing the
 * same slot of the same offering may sit side by side, up to its capacity.
 */
@Service
public class BookingService {

	private static final Logger log = LoggerFactory.getLogger(BookingService.class);

	/** A write conflict means "someone else booked this provider at the same moment": try again. */
	static final int MAX_ATTEMPTS = 8;

	/** Slots asked for at once. */
	public static final int MAX_RANGE_DAYS = 31;

	static final String REFERENCE_ALPHABET = "23456789ABCDEFGHJKMNPQRSTVWXYZ";

	private static final SecureRandom RANDOM = new SecureRandom();

	private final OfferingResolver offerings;
	private final AvailabilityService availability;
	private final PaymentService payments;
	private final ClientService clients;
	private final ReservationService reservations;
	private final MongoTemplate mongo;
	private final TransactionTemplate tx;
	private final BookingProperties properties;
	private final CommerceProperties commerce;
	private final Clock clock;

	public BookingService(OfferingResolver offerings, AvailabilityService availability, PaymentService payments,
			ClientService clients, ReservationService reservations, MongoTemplate mongo,
			PlatformTransactionManager transactionManager, BookingProperties properties, CommerceProperties commerce,
			Clock clock) {
		this.offerings = offerings;
		this.availability = availability;
		this.payments = payments;
		this.clients = clients;
		this.reservations = reservations;
		this.mongo = mongo;
		this.tx = new TransactionTemplate(transactionManager);
		this.properties = properties;
		this.commerce = commerce;
		this.clock = clock;
	}

	// ── Slots ────────────────────────────────────────────────────────────────

	/** {@code from} / {@code to} are local dates, both included; by default the next 14 days. */
	public BookingDtos.SlotsView slots(OfferingType type, String id, LocalDate from, LocalDate to) {
		Offering o = offerings.bookable(type, id);
		Instant now = clock.instant();
		LocalDate first = from == null ? LocalDate.now(clock.withZone(SlotCalculator.ZONE)) : from;
		LocalDate last = to == null ? first.plusDays(13) : to;
		if (last.isBefore(first)) {
			throw UserService.invalidField("to", "to must not be before from");
		}
		if (ChronoUnit.DAYS.between(first, last) >= MAX_RANGE_DAYS) {
			throw UserService.invalidField("to", "At most " + MAX_RANGE_DAYS + " days at once");
		}
		AvailabilityRule rule = availability.find(o.type(), o.id()).orElse(null);
		List<SlotCalculator.Slot> slots = List.of();
		List<SlotCalculator.Range> ranges = List.of();
		if (rule != null) {
			Instant rangeStart = first.atStartOfDay(SlotCalculator.ZONE).toInstant();
			Instant rangeEnd = last.plusDays(1).atStartOfDay(SlotCalculator.ZONE).toInstant();
			List<SlotCalculator.Busy> busy = busy(o.providerType(), o.providerId(), rangeStart, rangeEnd, now);
			if (type.isHourly()) {
				ranges = SlotCalculator.ranges(rule, o, first, last, now, busy);
			}
			else {
				slots = SlotCalculator.slots(rule, o, first, last, now, busy);
			}
		}
		return new BookingDtos.SlotsView(o.type(), o.id(), o.title(), SlotCalculator.ZONE.getId(), o.unit(), o.unitPrice(),
				o.currency(), o.durationMinutes(), o.capacity(), o.minHours(), o.maxHours(),
				Math.max(o.minNoticeHours(), SlotCalculator.NOTICE_FLOOR_HOURS), first, last, slots, ranges);
	}

	// ── Booking ──────────────────────────────────────────────────────────────

	public record Created(Reservation reservation, Payment payment) {
	}

	/**
	 * Holds the time for {@code BOOKING_PAYMENT_MINUTES} and starts the payment. The client pays
	 * with the returned payment's {@code clientSecret}; the provider then has until
	 * {@code confirmBy} to accept.
	 */
	public Created create(String userId, BookingDtos.BookingRequest req) {
		Client client = clients.requireOwn(userId);
		Offering o = offerings.bookable(req.offeringType(), req.offeringId());
		Instant now = clock.instant();
		AvailabilityRule rule = availability.find(o.type(), o.id())
			.orElseThrow(() -> new AppException(ErrorCode.BOOKING_SLOT_UNAVAILABLE, "No time is open for booking yet"));
		Instant start = req.startAt();
		Instant end;
		int participants;
		Integer hours = null;
		long amount;
		if (o.type().isHourly()) {
			if (req.hours() == null) {
				throw UserService.invalidField("hours", "How many hours (" + o.minHours() + " to " + o.maxHours() + ")");
			}
			if (req.hours() < o.minHours() || req.hours() > o.maxHours()) {
				throw UserService.invalidField("hours", "This tour lasts " + o.minHours() + " to " + o.maxHours() + " hours");
			}
			hours = req.hours();
			participants = req.participants() == null ? 1 : req.participants();
			end = start.plus(Duration.ofHours(hours));
			if (!SlotCalculator.isOpenForHours(rule, o, start, end, now)) {
				throw unavailable();
			}
			amount = Math.multiplyExact(o.unitPrice(), hours);
		}
		else {
			if (req.participants() == null) {
				throw UserService.invalidField("participants", "How many people (1 to " + o.capacity() + ")");
			}
			if (req.participants() > o.capacity()) {
				throw UserService.invalidField("participants", "At most " + o.capacity() + " people per session");
			}
			participants = req.participants();
			end = start.plus(Duration.ofMinutes(o.durationMinutes()));
			if (!SlotCalculator.isSlotStart(rule, o, start, now)) {
				throw unavailable();
			}
			amount = Math.multiplyExact(o.unitPrice(), participants);
		}

		Reservation r = new Reservation(new ObjectId().toHexString(), reference(), o.type(), o.id(), o.providerType(),
				o.providerId(), o.providerUserId(), client.getId(), userId);
		r.setStartAt(start);
		r.setEndAt(end);
		r.setTimezone(SlotCalculator.ZONE.getId());
		r.setParticipants(participants);
		r.setHours(hours);
		r.setSnapshot(o.snapshot());
		r.setAmount(amount);
		r.setCurrency(o.currency());
		r.setCommissionPercent(commerce.commissionPercent());
		r.setPaymentDueBy(now.plus(Duration.ofMinutes(properties.paymentMinutes())));
		r.setClientMessage(req.message() == null || req.message().isBlank() ? null : req.message().trim());
		r.setStatusHistory(List.of(new Reservation.StatusChange(null, ReservationStatus.PENDING_PAYMENT, now, userId,
				"CLIENT", null)));

		Reservation saved = insertHoldingTheProvider(r, o, now);
		Payment payment;
		try {
			payment = payments.create(Payment.Purpose.BOOKING, saved.getId(), client.getId(), amount, saved.getCurrency());
		}
		catch (AppException ex) {
			reservations.expireUnstartedPayment(saved);
			throw ex;
		}
		return new Created(reservations.attachPayment(saved, payment.getId()), payment);
	}

	private Reservation insertHoldingTheProvider(Reservation r, Offering o, Instant now) {
		String lock = o.providerType() + ":" + o.providerId();
		for (int attempt = 1;; attempt++) {
			try {
				return tx.execute(status -> {
					mongo.upsert(Query.query(Criteria.where("_id").is(lock)), new Update().inc("n", 1),
							Collections.PROVIDER_LOCKS);
					List<SlotCalculator.Busy> busy = busy(o.providerType(), o.providerId(), r.getStartAt(), r.getEndAt(),
							now);
					requireFree(o, r, busy);
					return mongo.insert(r);
				});
			}
			catch (AppException ex) {
				throw ex;
			}
			catch (RuntimeException ex) {
				if (!retryable(ex)) {
					throw ex;
				}
				// A commit whose result was lost may have gone through.
				Reservation committed = mongo.findById(r.getId(), Reservation.class);
				if (committed != null) {
					return committed;
				}
				if (attempt >= MAX_ATTEMPTS) {
					log.warn("booking of {} gave up after {} attempts: {}", lock, attempt, ex.toString());
					throw new AppException(ErrorCode.CONFLICT,
							"Many people are booking this right now: try again in a moment");
				}
				r.setReference(reference());
				pause(attempt);
			}
		}
	}

	/** Fixed slots: only the same slot of the same offering may share the time, up to capacity. */
	private static void requireFree(Offering o, Reservation r, List<SlotCalculator.Busy> busy) {
		if (o.type().isHourly()) {
			if (!busy.isEmpty()) {
				throw unavailable();
			}
			return;
		}
		int taken = 0;
		for (SlotCalculator.Busy b : busy) {
			if (b.offeringType() != o.type() || !b.offeringId().equals(o.id()) || !b.start().equals(r.getStartAt())) {
				throw unavailable();
			}
			taken += b.participants();
		}
		int left = o.capacity() - taken;
		if (r.getParticipants() > left) {
			throw new AppException(ErrorCode.BOOKING_SLOT_FULL,
					left <= 0 ? "This session is full" : "Only " + left + " places are left in this session",
					Map.of("seatsLeft", Math.max(0, left)));
		}
	}

	/**
	 * Keeps this time for something else than a booking (D-213), in the caller's transaction: a booking made at the same
	 * moment makes one of the two fail. The same {@code id} again moves it.
	 *
	 * @throws AppException PROVIDER_BUSY when the provider has a booking or something else then
	 */
	public void hold(ProviderHold hold) {
		mongo.upsert(Query.query(Criteria.where("_id").is(hold.providerType() + ":" + hold.providerId())),
				new Update().inc("n", 1), Collections.PROVIDER_LOCKS);
		mongo.remove(Query.query(Criteria.where("_id").is(hold.id())), ProviderHold.class);
		if (!busy(hold.providerType(), hold.providerId(), hold.startAt(), hold.endAt(), clock.instant()).isEmpty()) {
			throw new AppException(ErrorCode.PROVIDER_BUSY);
		}
		mongo.insert(hold);
	}

	/** In the caller's transaction, if there is one. */
	public void release(String holdId) {
		mongo.remove(Query.query(Criteria.where("_id").is(holdId)), ProviderHold.class);
	}

	/** The provider's bookings, and what else they do, that hold time between {@code from} and {@code to}. */
	List<SlotCalculator.Busy> busy(ProviderType type, String providerId, Instant from, Instant to, Instant now) {
		Stream<SlotCalculator.Busy> booked = mongo
			.find(ReservationService.holdingTime(type, providerId, from, to, now), Reservation.class)
			.stream()
			.map(b -> new SlotCalculator.Busy(b.getOfferingType(), b.getOfferingId(), b.getStartAt(), b.getEndAt(),
					b.getParticipants()));
		// Of no offering: it shares its time with no booking.
		Stream<SlotCalculator.Busy> held = mongo
			.find(Query.query(Criteria.where("providerType").is(type).and("providerId").is(providerId).and("startAt").lt(to)
				.and("endAt").gt(from)), ProviderHold.class)
			.stream()
			.map(h -> new SlotCalculator.Busy(null, h.id(), h.startAt(), h.endAt(), 0));
		return Stream.concat(booked, held).toList();
	}

	static boolean retryable(Throwable ex) {
		for (Throwable t = ex; t != null; t = t.getCause()) {
			if (t instanceof DuplicateKeyException) {
				return true;
			}
			if (t instanceof MongoException m && (m.hasErrorLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL)
					|| m.hasErrorLabel(MongoException.UNKNOWN_TRANSACTION_COMMIT_RESULT_LABEL) || m.getCode() == 112
					|| m.getCode() == 11000)) {
				return true;
			}
		}
		return false;
	}

	private static void pause(int attempt) {
		try {
			Thread.sleep(RANDOM.nextInt(5, 20) * (long) attempt);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new AppException(ErrorCode.CONFLICT, "The booking was interrupted: try again");
		}
	}

	/** {@code MS-B-} and 6 characters that cannot be misread (no 0/O, 1/I/L, U). */
	static String reference() {
		StringBuilder sb = new StringBuilder("MS-B-");
		for (int i = 0; i < 6; i++) {
			sb.append(REFERENCE_ALPHABET.charAt(RANDOM.nextInt(REFERENCE_ALPHABET.length())));
		}
		return sb.toString();
	}

	private static AppException unavailable() {
		return new AppException(ErrorCode.BOOKING_SLOT_UNAVAILABLE);
	}
}
