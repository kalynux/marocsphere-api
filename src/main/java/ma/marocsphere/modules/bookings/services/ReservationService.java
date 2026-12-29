package ma.marocsphere.modules.bookings.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

import ma.marocsphere.config.BookingProperties;
import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.jobs.JobRuns;
import ma.marocsphere.core.reminders.Reminders;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.bookings.events.ReservationEvents;
import ma.marocsphere.modules.bookings.models.OfferingType;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.bookings.models.Reservation;
import ma.marocsphere.modules.bookings.models.ReservationStatus;
import ma.marocsphere.modules.bookings.repositories.ReservationRepository;
import ma.marocsphere.modules.clients.services.ClientService;
import ma.marocsphere.modules.experiences.services.ExperienceService;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.payments.events.PaymentEvents;
import ma.marocsphere.modules.payments.models.Payment;
import ma.marocsphere.modules.payments.services.PaymentService;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;

/**
 * A booking after it is made (ADR-002 D-3): who may move it, where to, and what happens to the
 * money (D-44):
 * <ul>
 *   <li>The provider accepts (the card is charged) or rejects (the hold is released).</li>
 *   <li>The client cancels before the start: nothing is charged before the provider accepted; a
 *       confirmed booking is refunded in full at least {@code BOOKING_FREE_CANCEL_HOURS} before
 *       the start, not at all after.</li>
 *   <li>The provider or an admin cancels: always a full refund.</li>
 *   <li>After the session the provider marks it completed or no-show; a job completes it
 *       otherwise. Jobs also expire unpaid and unanswered bookings.</li>
 * </ul>
 *
 * <p>Each move is written first, guarded by {@code version}, and only then is the payment
 * provider called; if that call fails, the move is undone. So two people acting at once (the
 * provider accepting while the client cancels) cannot both win.
 */
@Service
public class ReservationService {

	private static final Logger log = LoggerFactory.getLogger(ReservationService.class);

	/** At most this many bookings per job run; the next run takes the rest. */
	static final int JOB_BATCH = 200;

	/** The provider must answer this long before the start at the latest. */
	static final Duration CONFIRM_BEFORE_START = Duration.ofHours(2);

	/** …and this long before the card hold ends. */
	static final Duration CONFIRM_BEFORE_HOLD_ENDS = Duration.ofHours(12);

	/** The provider is reminded to answer this long before {@code confirmBy} (D-90)… */
	static final Duration ANSWER_REMINDER = Duration.ofHours(12);

	/** …and the client of their session this long before it starts. */
	static final Duration SESSION_REMINDER = Duration.ofHours(24);

	/** {@link #completedProviders} reads at most this many completed bookings of one client. */
	static final int COMPLETED_SCAN = 1000;

	public static final String SYSTEM = "SYSTEM";

	/** Who is acting: their account and role, or {@link #SYSTEM} for a job. */
	public record Actor(String userId, String role) {

		static final Actor JOB = new Actor(null, SYSTEM);
	}

	private final ReservationRepository repository;
	private final MongoTemplate mongo;
	private final PaymentService payments;
	private final ClientService clients;
	private final ArtisanService artisans;
	private final GuideService guides;
	private final ExperienceService experiences;
	private final BookingProperties properties;
	private final Clock clock;
	private final ApplicationEventPublisher events;
	private final Transactions transactions;
	private final Reminders reminders;

	public ReservationService(ReservationRepository repository, MongoTemplate mongo,
			PaymentService payments, ClientService clients,
			ArtisanService artisans, GuideService guides, ExperienceService experiences, BookingProperties properties,
			Clock clock, ApplicationEventPublisher events, Transactions transactions, Reminders reminders) {
		this.repository = repository;
		this.mongo = mongo;
		this.payments = payments;
		this.clients = clients;
		this.artisans = artisans;
		this.guides = guides;
		this.experiences = experiences;
		this.properties = properties;
		this.clock = clock;
		this.events = events;
		this.transactions = transactions;
		this.reminders = reminders;
	}

	// ── Reading ──────────────────────────────────────────────────────────────

	public record Filter(ReservationStatus status, OfferingType offeringType, String offeringId, ProviderType providerType,
			String providerId, String clientId, String reference, Instant from, Instant to) {

		public static Filter none() {
			return new Filter(null, null, null, null, null, null, null, null, null);
		}
	}

	public Page<Reservation> clientPage(String userId, Filter f, Pageable pageable) {
		return page(criteria(f).and("clientId").is(clients.requireOwn(userId).getId()), pageable);
	}

	public Reservation clientReservation(String userId, String id) {
		String clientId = clients.requireOwn(userId).getId();
		return find(id).filter(r -> r.getClientId().equals(clientId)).orElseThrow(ReservationService::notFound);
	}

	public Page<Reservation> providerPage(ProviderType type, String userId, Filter f, Pageable pageable) {
		return page(criteria(f).and("providerType").is(type).and("providerId").is(providerId(type, userId)), pageable);
	}

	public Reservation providerReservation(ProviderType type, String userId, String id) {
		String providerId = providerId(type, userId);
		return find(id).filter(r -> r.getProviderType() == type && r.getProviderId().equals(providerId))
			.orElseThrow(ReservationService::notFound);
	}

	public Page<Reservation> adminPage(Filter f, Pageable pageable) {
		Criteria c = criteria(f);
		if (f.providerType() != null) {
			c = c.and("providerType").is(f.providerType());
		}
		if (f.providerId() != null) {
			c = c.and("providerId").is(UserService.validId(f.providerId(), "providerId"));
		}
		if (f.clientId() != null) {
			c = c.and("clientId").is(UserService.validId(f.clientId(), "clientId"));
		}
		if (f.reference() != null && !f.reference().isBlank()) {
			c = c.and("reference").is(f.reference().trim().toUpperCase());
		}
		return page(c, pageable);
	}

	public Reservation require(String id) {
		return find(id).orElseThrow(ReservationService::notFound);
	}

	// ── The provider ─────────────────────────────────────────────────────────

	/** Charges the client. Refused once {@code confirmBy} has passed: the booking is expiring. */
	public Reservation accept(ProviderType type, String userId, String id) {
		Reservation r = providerReservation(type, userId, id);
		requireStatus(r, ReservationStatus.AWAITING_CONFIRMATION);
		if (r.getConfirmBy() != null && !clock.instant().isBefore(r.getConfirmBy())) {
			throw new AppException(ErrorCode.BOOKING_INVALID_STATUS, "Too late to accept: the booking is expiring");
		}
		return moveThenPay(r, ReservationStatus.CONFIRMED, actor(type, userId), null,
				moved -> payments.capture(moved.getPaymentId()));
	}

	/** Releases the client's card; {@code reason} is shown to the client. */
	public Reservation reject(ProviderType type, String userId, String id, String reason) {
		Reservation r = providerReservation(type, userId, id);
		requireStatus(r, ReservationStatus.AWAITING_CONFIRMATION);
		String why = requireReason(reason);
		r.setRejectionReason(why);
		return moveThenPay(r, ReservationStatus.REJECTED, actor(type, userId), why, moved -> release(moved, null, why));
	}

	/** A confirmed booking the provider can no longer give: the client gets everything back. */
	public Reservation providerCancel(ProviderType type, String userId, String id, String reason) {
		Reservation r = providerReservation(type, userId, id);
		requireStatus(r, ReservationStatus.CONFIRMED);
		if (!clock.instant().isBefore(r.getEndAt())) {
			throw new AppException(ErrorCode.BOOKING_INVALID_STATUS, "The session is over: mark it completed or no-show");
		}
		return cancel(r, actor(type, userId), requireReason(reason), null);
	}

	public Reservation complete(ProviderType type, String userId, String id) {
		return close(providerReservation(type, userId, id), ReservationStatus.COMPLETED, actor(type, userId));
	}

	/** The client did not come: nothing is refunded. */
	public Reservation noShow(ProviderType type, String userId, String id) {
		return close(providerReservation(type, userId, id), ReservationStatus.NO_SHOW, actor(type, userId));
	}

	private Reservation close(Reservation r, ReservationStatus to, Actor by) {
		requireStatus(r, ReservationStatus.CONFIRMED);
		if (clock.instant().isBefore(r.getEndAt())) {
			throw new AppException(ErrorCode.BOOKING_INVALID_STATUS, "The session has not ended yet");
		}
		Reservation closed = move(r, to, by, null);
		counted(closed);
		return closed;
	}

	// ── The client ───────────────────────────────────────────────────────────

	/**
	 * Before the start only. Unpaid or not yet accepted: nothing was charged, the hold is
	 * released. Confirmed: a full refund at least {@code BOOKING_FREE_CANCEL_HOURS} ahead, none
	 * after (D-44).
	 */
	public Reservation clientCancel(String userId, String id, String reason) {
		Reservation r = clientReservation(userId, id);
		if (!r.getStatus().isActive()) {
			throw invalidStatus(r);
		}
		Instant now = clock.instant();
		if (!now.isBefore(r.getStartAt())) {
			throw new AppException(ErrorCode.BOOKING_INVALID_STATUS, "The session has started: it can no longer be cancelled");
		}
		Long refund = null;
		if (r.getStatus() == ReservationStatus.CONFIRMED) {
			boolean freeCancel = !now.plus(Duration.ofHours(properties.freeCancelHours())).isAfter(r.getStartAt());
			refund = freeCancel ? r.getAmount() : 0L;
		}
		return cancel(r, new Actor(userId, "CLIENT"), blankToNull(reason), refund);
	}

	// ── Admin ────────────────────────────────────────────────────────────────

	/** Any active booking, always with a full refund (replaces the legacy hard delete, #129). */
	public Reservation adminCancel(String adminUserId, String id, String reason) {
		Reservation r = require(id);
		if (!r.getStatus().isActive()) {
			throw invalidStatus(r);
		}
		return cancel(r, new Actor(adminUserId, "ADMIN"), requireReason(reason), null);
	}

	/**
	 * Money back on a closed booking that was charged (a goodwill gesture, a complaint settled;
	 * 3.12): at most what is left. The provider's earning follows the refund (D-67).
	 */
	public Reservation adminRefund(String adminUserId, String id, long amount, String reason) {
		Reservation r = require(id);
		if (r.getStatus() != ReservationStatus.COMPLETED && r.getStatus() != ReservationStatus.NO_SHOW
				&& r.getStatus() != ReservationStatus.CANCELLED) {
			throw new AppException(ErrorCode.BOOKING_INVALID_STATUS,
					"Only a completed, no-show or cancelled booking can be refunded: cancel an active one instead");
		}
		Payment p = r.getPaymentId() == null ? null : payments.find(r.getPaymentId()).orElse(null);
		if (p == null || !p.getStatus().isCharged() || p.refundable() <= 0) {
			throw new AppException(ErrorCode.BOOKING_NOT_REFUNDABLE);
		}
		if (amount > p.refundable()) {
			throw UserService.invalidField("amount", "At most " + p.refundable() + " can be refunded");
		}
		String why = requireReason(reason);
		long refunded = payments.release(p.getId(), amount, why);
		for (int attempt = 0;; attempt++) {
			r.setRefundAmount((r.getRefundAmount() == null ? 0 : r.getRefundAmount()) + refunded);
			try {
				Reservation refund = r;
				Reservation saved = transactions.write(() -> {
					Reservation written = repository.save(refund);
					events.publishEvent(new ReservationEvents.Refunded(written, refunded, p.getAmountRefunded() + refunded));
					return written;
				});
				log.info("booking {} refunded {} by {}", saved.getReference(), refunded, adminUserId);
				return saved;
			}
			catch (OptimisticLockingFailureException ex) {
				if (attempt >= 2) {
					log.error("booking {} was refunded {} but its refundAmount could not be saved", r.getReference(),
							refunded);
					throw new AppException(ErrorCode.CONFLICT, "Refunded, but the booking changed meanwhile: reload it");
				}
				r = require(id);
			}
		}
	}

	/** {@code refund} null: give back all that was charged (or release the hold). */
	private Reservation cancel(Reservation r, Actor by, String reason, Long refund) {
		boolean charged = r.getStatus() == ReservationStatus.CONFIRMED;
		r.setCancellationReason(reason);
		r.setCancelledBy(by.role());
		r.setRefundAmount(charged ? (refund == null ? r.getAmount() : refund) : null);
		Long toRefund = charged ? r.getRefundAmount() : null;
		return moveThenPay(r, ReservationStatus.CANCELLED, by, reason, moved -> release(moved, toRefund, reason));
	}

	// ── What the payment says ────────────────────────────────────────────────

	/**
	 * Paid in time: the provider has until {@code confirmBy} to accept (the earliest of 48 h, 12 h
	 * before the hold ends, 2 h before the start). Paid too late, or for a booking no longer
	 * waiting: the hold is released at once (its time may already be someone else's).
	 */
	@EventListener
	public void onPaymentAuthorized(PaymentEvents.Authorized event) {
		if (event.purpose() != Payment.Purpose.BOOKING) {
			return;
		}
		Reservation r = require(event.purposeId());
		Instant now = clock.instant();
		if (r.getStatus() == ReservationStatus.PENDING_PAYMENT && now.isBefore(r.getPaymentDueBy())) {
			r.setCaptureBefore(event.captureBefore());
			r.setConfirmBy(min(now.plus(Duration.ofHours(properties.confirmHours())),
					event.captureBefore().minus(CONFIRM_BEFORE_HOLD_ENDS), r.getStartAt().minus(CONFIRM_BEFORE_START)));
			move(r, ReservationStatus.AWAITING_CONFIRMATION, Actor.JOB, null);
			return;
		}
		if (r.getStatus() == ReservationStatus.PENDING_PAYMENT) {
			move(r, ReservationStatus.EXPIRED, Actor.JOB, "Paid after the payment time ran out");
		}
		payments.release(event.paymentId(), null, "The booking was no longer waiting for payment");
	}

	@EventListener
	public void onPaymentFailed(PaymentEvents.Failed event) {
		if (event.purpose() != Payment.Purpose.BOOKING) {
			return;
		}
		Reservation r = require(event.purposeId());
		if (r.getStatus() == ReservationStatus.PENDING_PAYMENT) {
			move(r, ReservationStatus.EXPIRED, Actor.JOB, event.reason());
		}
	}

	// ── Jobs (ADR-002 D-10) ──────────────────────────────────────────────────

	/** Not paid within {@code BOOKING_PAYMENT_MINUTES}: expired, the time is free again. */
	public int expireUnpaid(Instant now) {
		return sweep(Query.query(Criteria.where("status").is(ReservationStatus.PENDING_PAYMENT)
			.and("paymentDueBy").lte(now)), r -> expire(r, "Not paid in time"));
	}

	/** Not accepted by {@code confirmBy}: expired, the card released. */
	public int expireUnconfirmed(Instant now) {
		return sweep(Query.query(Criteria.where("status").is(ReservationStatus.AWAITING_CONFIRMATION)
			.and("confirmBy").lte(now)), r -> expire(r, "The provider did not answer in time"));
	}

	/** Confirmed and over for {@code BOOKING_AUTO_COMPLETE_HOURS}: completed. */
	public int autoComplete(Instant now) {
		Instant endedBefore = now.minus(Duration.ofHours(properties.autoCompleteHours()));
		return sweep(Query.query(Criteria.where("status").is(ReservationStatus.CONFIRMED)
			.and("endAt").lte(endedBefore)),
				r -> counted(move(r, ReservationStatus.COMPLETED, Actor.JOB, "Completed automatically")));
	}

	/** Not answered, and the booking expires soon: the provider is reminded, once (D-90). */
	public int remindToAnswer(Instant now) {
		List<Reservation> due = mongo
			.find(Query.query(Criteria.where("status").is(ReservationStatus.AWAITING_CONFIRMATION)
				.and("confirmBy").gt(now).lte(now.plus(ANSWER_REMINDER))).with(Sort.by("confirmBy")), Reservation.class)
			.stream()
			.filter(r -> !now.isBefore(Reminders.timeBefore(r.getConfirmBy(), ANSWER_REMINDER,
					movedAt(r, ReservationStatus.AWAITING_CONFIRMATION))))
			.toList();
		return reminders.send(due, now, r -> "booking-answer:" + r.getId(), r -> find(r.getId())
			.filter(current -> current.getStatus() == ReservationStatus.AWAITING_CONFIRMATION)
			.map(ReservationEvents.AnswerDue::new));
	}

	/**
	 * The session is tomorrow: the client is reminded, once. Not when the booking was confirmed later than
	 * that: the confirmation has just told them (D-90).
	 */
	public int remindOfSession(Instant now) {
		List<Reservation> due = mongo
			.find(Query.query(Criteria.where("status").is(ReservationStatus.CONFIRMED)
				.and("startAt").gt(now).lte(now.plus(SESSION_REMINDER))).with(Sort.by("startAt")), Reservation.class)
			.stream()
			.filter(r -> !movedAt(r, ReservationStatus.CONFIRMED).isAfter(r.getStartAt().minus(SESSION_REMINDER)))
			.toList();
		return reminders.send(due, now, r -> "booking-session:" + r.getId(), r -> find(r.getId())
			.filter(current -> current.getStatus() == ReservationStatus.CONFIRMED)
			.map(ReservationEvents.SessionSoon::new));
	}

	/** When the booking last went to this status. */
	private static Instant movedAt(Reservation r, ReservationStatus to) {
		return r.getStatusHistory()
			.stream()
			.filter(change -> change.to() == to)
			.map(Reservation.StatusChange::at)
			.max(Instant::compareTo)
			.orElse(r.getCreatedAt());
	}

	private void expire(Reservation r, String reason) {
		moveThenPay(r, ReservationStatus.EXPIRED, Actor.JOB, reason, moved -> release(moved, null, reason));
	}

	private int sweep(Query query, Consumer<Reservation> action) {
		int done = 0;
		for (Reservation r : mongo.find(query.limit(JOB_BATCH), Reservation.class)) {
			try {
				action.accept(r);
				done++;
			}
			catch (RuntimeException ex) {
				// Moved by someone meanwhile, or the payment provider is down: the next run retries.
				log.warn("booking job skipped {}: {}", r.getReference(), ex.toString());
				JobRuns.itemFailed(r.getReference(), ex);
			}
		}
		return done;
	}

	// ── Used by reviews (3.6, D-56) ──────────────────────────────────────────

	/**
	 * Charged bookings that moved to one of {@code statuses} since then (the earnings catch-up,
	 * 3.12), at most 500, oldest first.
	 */
	public List<Reservation> closedSince(Instant since, Collection<ReservationStatus> statuses) {
		Query q = Query.query(Criteria.where("status").in(statuses).and("paymentId").ne(null).and("updatedAt").gte(since))
			.with(Sort.by("updatedAt")).limit(500);
		return mongo.find(q, Reservation.class);
	}

	/**
	 * Bookings completed after {@code from} and until {@code to}, by the provider or by the job: whose clients
	 * may be invited to review (P2.6). The session itself ended before, by {@code BOOKING_AUTO_COMPLETE_HOURS}
	 * at most when the job runs: a week more covers a job that was off. No limit: those already invited are left
	 * out later, and a limit would hide the others behind them.
	 */
	public List<Reservation> completedBetween(Instant from, Instant to) {
		Instant endedAfter = from.minus(Duration.ofHours(properties.autoCompleteHours())).minus(Duration.ofDays(7));
		return mongo.find(Query.query(Criteria.where("status").is(ReservationStatus.COMPLETED)
			.and("endAt").gt(endedAfter).lte(to)
			.and("statusHistory").elemMatch(Criteria.where("to").is(ReservationStatus.COMPLETED).and("at").gt(from).lte(to)))
			.with(Sort.by("endAt")), Reservation.class);
	}

	public record CompletedWith(ProviderType providerType, String providerId, Instant lastEndAt) {
	}

	/** Whether this client had a completed booking with this artisan or guide: who may review them. */
	public boolean hasCompleted(String clientId, ProviderType type, String providerId) {
		return mongo.exists(Query.query(Criteria.where("clientId").is(clientId)
			.and("providerType").is(type)
			.and("providerId").is(providerId)
			.and("status").is(ReservationStatus.COMPLETED)), Reservation.class);
	}

	/** Whether this client had a completed booking, with anyone. */
	public boolean hasCompleted(String clientId) {
		return mongo.exists(Query.query(Criteria.where("clientId").is(clientId)
			.and("status").is(ReservationStatus.COMPLETED)), Reservation.class);
	}

	/** Whether this client ever booked this artisan or guide, whatever came of it: who the provider may write to first (3.7, D-58). */
	public boolean hasBooked(String clientId, ProviderType type, String providerId) {
		return mongo.exists(Query.query(Criteria.where("clientId").is(clientId)
			.and("providerType").is(type)
			.and("providerId").is(providerId)), Reservation.class);
	}

	/** The artisans and guides this client had a completed booking with, the most recent first. */
	public List<CompletedWith> completedProviders(String clientId) {
		Query query = Query.query(Criteria.where("clientId").is(clientId).and("status").is(ReservationStatus.COMPLETED))
			.with(Sort.by(Sort.Direction.DESC, "endAt"))
			.limit(COMPLETED_SCAN);
		query.fields().include("providerType", "providerId", "endAt");
		Map<String, CompletedWith> byProvider = new LinkedHashMap<>();
		for (Reservation r : mongo.find(query, Reservation.class)) {
			byProvider.putIfAbsent(r.getProviderType() + ":" + r.getProviderId(),
					new CompletedWith(r.getProviderType(), r.getProviderId(), r.getEndAt()));
		}
		return List.copyOf(byProvider.values());
	}

	// ── Used by BookingService ───────────────────────────────────────────────

	Reservation attachPayment(Reservation r, String paymentId) {
		r.setPaymentId(paymentId);
		return save(r, null);
	}

	/** The payment could not even start: the booking frees its time at once. */
	void expireUnstartedPayment(Reservation r) {
		try {
			move(r, ReservationStatus.EXPIRED, Actor.JOB, "The payment could not start");
		}
		catch (RuntimeException ex) {
			log.warn("could not expire {} after a payment failure: {}", r.getReference(), ex.toString());
		}
	}

	/**
	 * Active bookings of a provider overlapping {@code from}..{@code to}. An unpaid one past its
	 * payment time no longer counts, even before the job expires it.
	 */
	static Query holdingTime(ProviderType type, String providerId, Instant from, Instant to, Instant now) {
		Criteria holding = new Criteria().orOperator(
				Criteria.where("status").in(ReservationStatus.AWAITING_CONFIRMATION, ReservationStatus.CONFIRMED),
				Criteria.where("status").is(ReservationStatus.PENDING_PAYMENT).and("paymentDueBy").gt(now));
		return Query.query(new Criteria().andOperator(Criteria.where("providerType").is(type)
			.and("providerId").is(providerId)
			.and("startAt").lt(to)
			.and("endAt").gt(from), holding));
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	/** Writes the move and tells the rest of the app (notifications, mails, earnings). */
	private Reservation move(Reservation r, ReservationStatus to, Actor by, String reason) {
		return write(r, to, by, reason, new ReservationEvents.Moved(r, r.getStatus()));
	}

	private Reservation write(Reservation r, ReservationStatus to, Actor by, String reason, Object event) {
		List<Reservation.StatusChange> history = new ArrayList<>(r.getStatusHistory());
		history.add(new Reservation.StatusChange(r.getStatus(), to, clock.instant(), by.userId(), by.role(), reason));
		r.setStatusHistory(history);
		r.setStatus(to);
		return save(r, event);
	}

	/** Writes the move, then calls the payment provider; undoes the move if that call fails. */
	private Reservation moveThenPay(Reservation r, ReservationStatus to, Actor by, String reason,
			Consumer<Reservation> pay) {
		ReservationStatus from = r.getStatus();
		Reservation moved = write(r, to, by, reason, new ReservationEvents.Moving(r, from));
		try {
			pay.accept(moved);
		}
		catch (RuntimeException ex) {
			try {
				List<Reservation.StatusChange> history = new ArrayList<>(moved.getStatusHistory());
				history.removeLast();
				moved.setStatusHistory(history);
				moved.setStatus(from);
				moved.setRefundAmount(null);
				if (to == ReservationStatus.CANCELLED) {
					moved.setCancellationReason(null);
					moved.setCancelledBy(null);
				}
				if (to == ReservationStatus.REJECTED) {
					moved.setRejectionReason(null);
				}
				save(moved, new ReservationEvents.MoveUndone(moved, to));
			}
			catch (RuntimeException undo) {
				log.error("could not undo {} → {} on {} after a payment failure: {}", from, to, moved.getReference(),
						undo.toString());
			}
			throw ex;
		}
		events.publishEvent(new ReservationEvents.Moved(moved, from));
		return moved;
	}

	/** A completed experience counts in its {@code bookingsCount}; a no-show does not. */
	private void counted(Reservation r) {
		if (r.getStatus() == ReservationStatus.COMPLETED && r.getOfferingType() == OfferingType.EXPERIENCE) {
			experiences.countCompletedBooking(r.getOfferingId());
		}
	}

	private void release(Reservation r, Long refund, String reason) {
		if (r.getPaymentId() != null) {
			payments.release(r.getPaymentId(), refund, reason);
		}
	}

	/** Saves the booking and tells {@code event} in the same transaction; null tells nothing. */
	private Reservation save(Reservation r, Object event) {
		try {
			return transactions.write(() -> {
				Reservation saved = repository.save(r);
				if (event != null) {
					events.publishEvent(event);
				}
				return saved;
			});
		}
		catch (OptimisticLockingFailureException ex) {
			throw new AppException(ErrorCode.CONFLICT, "The booking changed meanwhile: reload it and try again");
		}
	}

	private String providerId(ProviderType type, String userId) {
		return switch (type) {
			case ARTISAN -> artisans.requireOwn(userId).getId();
			case GUIDE -> guides.requireOwn(userId).getId();
		};
	}

	private static Actor actor(ProviderType type, String userId) {
		return new Actor(userId, type.name());
	}

	private static Criteria criteria(Filter f) {
		Criteria c = new Criteria();
		if (f.status() != null) {
			c = c.and("status").is(f.status());
		}
		if (f.offeringType() != null) {
			c = c.and("offeringType").is(f.offeringType());
		}
		if (f.offeringId() != null) {
			c = c.and("offeringId").is(UserService.validId(f.offeringId(), "offeringId"));
		}
		if (f.from() != null || f.to() != null) {
			Criteria start = c.and("startAt");
			if (f.from() != null) {
				start.gte(f.from());
			}
			if (f.to() != null) {
				start.lt(f.to());
			}
		}
		return c;
	}

	private Page<Reservation> page(Criteria criteria, Pageable pageable) {
		Query query = Query.query(criteria);
		Query count = Query.of(query).limit(0).skip(0);
		List<Reservation> content = mongo.find(query.with(pageable), Reservation.class);
		return PageableExecutionUtils.getPage(content, pageable, () -> mongo.count(count, Reservation.class));
	}

	private Optional<Reservation> find(String id) {
		return id == null || !ObjectId.isValid(id) ? Optional.empty() : repository.findById(id);
	}

	private static void requireStatus(Reservation r, ReservationStatus expected) {
		if (r.getStatus() != expected) {
			throw invalidStatus(r);
		}
	}

	private static AppException invalidStatus(Reservation r) {
		return new AppException(ErrorCode.BOOKING_INVALID_STATUS,
				"The booking is " + r.getStatus() + ": it cannot do this now");
	}

	private static String requireReason(String reason) {
		String why = blankToNull(reason);
		if (why == null) {
			throw UserService.invalidField("reason", "Say why: the client reads it");
		}
		return why;
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}

	private static Instant min(Instant... instants) {
		return Stream.of(instants).min(Instant::compareTo).orElseThrow();
	}

	static AppException notFound() {
		return new AppException(ErrorCode.NOT_FOUND, "Booking not found");
	}
}
