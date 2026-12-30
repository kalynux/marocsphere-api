package ma.marocsphere.modules.notifications.services;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.mongodb.MongoException;
import ma.marocsphere.config.AppLinksProperties;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.Address;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.bookings.events.ReservationEvents;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.bookings.models.Reservation;
import ma.marocsphere.modules.bookings.models.ReservationStatus;
import ma.marocsphere.modules.catalog.events.ProductEvents;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.departures.events.DepartureEvents;
import ma.marocsphere.modules.departures.models.Departure;
import ma.marocsphere.modules.experiences.events.ExperienceEvents;
import ma.marocsphere.modules.experiences.models.Experience;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.mail.dto.NewMail;
import ma.marocsphere.modules.mail.models.MailLanguage;
import ma.marocsphere.modules.mail.models.MailTemplate;
import ma.marocsphere.modules.mail.services.MailService;
import ma.marocsphere.modules.mail.templates.MailRenderer;
import ma.marocsphere.modules.messaging.events.MessagingEvents;
import ma.marocsphere.modules.messaging.models.Conversation;
import ma.marocsphere.modules.messaging.models.ConversationType;
import ma.marocsphere.modules.messaging.models.Message;
import ma.marocsphere.modules.orders.events.OrderEvents;
import ma.marocsphere.modules.orders.models.Order;
import ma.marocsphere.modules.orders.models.OrderStatus;
import ma.marocsphere.modules.orders.services.OrderService;
import ma.marocsphere.modules.payouts.events.PayoutEvents;
import ma.marocsphere.modules.payouts.models.Payout;
import ma.marocsphere.modules.payouts.models.PayoutAccount;
import ma.marocsphere.modules.reviews.events.ReviewEvents;
import ma.marocsphere.modules.reviews.models.Review;
import ma.marocsphere.modules.trips.events.TripEvents;
import ma.marocsphere.modules.trips.models.TripGroup;
import ma.marocsphere.modules.trips.models.TripMemberStatus;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Turns the events behind {@link NotificationProducers} into mails (launch plan P1.2, D-78). Who hears
 * what is the same, except:
 * <ul>
 *   <li>a payment for several orders sends the client one mail, with all of them;</li>
 *   <li>a message sends one only when it is still unread {@link #MESSAGE_WAIT} later;</li>
 *   <li>a client who cancels gets one when money comes back to them;</li>
 *   <li>a completed session sends none: a client is invited to review a day after a session or a
 *       delivery, once for each artisan or guide (P2.6, D-90).</li>
 * </ul>
 *
 * <p>A mail is written just before the change is committed, in its transaction (D-79): both are saved,
 * or neither is. An event told outside a transaction writes nothing, so a module that publishes one
 * for a mail saves and tells in one transaction ({@code core.database.Transactions}). A move that asks
 * the payment provider is told while it is not final: its mail waits until the provider agrees, and is
 * withdrawn if it refuses.
 */
@Component
public class MailProducers {

	private static final Logger log = LoggerFactory.getLogger(MailProducers.class);

	/** Read the same in the three languages. */
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT);

	/** Someone who is reading the conversation gets no mail about it. */
	static final Duration MESSAGE_WAIT = Duration.ofMinutes(10);

	/**
	 * Longer than the payment provider may take to answer (see {@code STRIPE_TIMEOUT}). Reached only when
	 * the API stopped between the move and its end: the move is saved, so its mail is right.
	 */
	static final Duration PAYMENT_WAIT = Duration.ofMinutes(5);

	private final MailService mails;
	private final MailRenderer words;
	private final AppLinksProperties links;
	private final UserService users;
	private final ArtisanService artisans;
	private final GuideService guides;
	private final OrderService orders;

	public MailProducers(MailService mails, MailRenderer words, AppLinksProperties links, UserService users,
			ArtisanService artisans, GuideService guides, OrderService orders) {
		this.mails = mails;
		this.words = words;
		this.links = links;
		this.users = users;
		this.artisans = artisans;
		this.guides = guides;
		this.orders = orders;
	}

	// ── Bookings ─────────────────────────────────────────────────────────────

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onReservationMoved(ReservationEvents.Moved event) {
		reservationMoved(event.reservation(), event.from(), Duration.ZERO);
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onReservationMoving(ReservationEvents.Moving event) {
		reservationMoved(event.reservation(), event.from(), PAYMENT_WAIT);
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onReservationMoveUndone(ReservationEvents.MoveUndone event) {
		mails.withdraw(bookingKey(event.reservation(), event.to()));
	}

	/** After the payment provider agreed: the mail written by {@link #onReservationMoving} may leave. */
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onReservationMoveFinal(ReservationEvents.Moved event) {
		release(bookingKey(event.reservation(), event.reservation().getStatus()));
		withdrawReminder(answerReminderKey(event.reservation()));
		withdrawReminder(sessionReminderKey(event.reservation()));
	}

	private void reservationMoved(Reservation r, ReservationStatus from, Duration wait) {
		boolean providerKnew = from == ReservationStatus.AWAITING_CONFIRMATION || from == ReservationStatus.CONFIRMED;
		String key = bookingKey(r, r.getStatus());
		switch (r.getStatus()) {
			case AWAITING_CONFIRMATION -> tell(r.getProviderUserId(), to -> booking(to, r, key,
					MailTemplate.BOOKING_TO_ANSWER, Integer.toString(r.getParticipants()), when(r, r.getConfirmBy(), to))
				.waiting(wait));
			case CONFIRMED -> tell(r.getClientUserId(), to -> booking(to, r, key, MailTemplate.BOOKING_CONFIRMED,
					money(r.getAmount(), r.getCurrency(), to)).waiting(wait));
			case REJECTED -> tell(r.getClientUserId(),
					to -> booking(to, r, key, MailTemplate.BOOKING_REJECTED, r.getRejectionReason()).waiting(wait));
			case EXPIRED -> {
				if (from == ReservationStatus.AWAITING_CONFIRMATION) {
					tell(r.getClientUserId(), to -> booking(to, r, key, MailTemplate.BOOKING_EXPIRED).waiting(wait));
					tell(r.getProviderUserId(),
							to -> booking(to, r, key, MailTemplate.BOOKING_NOT_ANSWERED).waiting(wait));
				}
			}
			case CANCELLED -> {
				boolean byClient = Role.CLIENT.name().equals(r.getCancelledBy());
				boolean byAdmin = Role.ADMIN.name().equals(r.getCancelledBy());
				boolean charged = from == ReservationStatus.CONFIRMED;
				// A client who cancels knows it: their mail is about the money they get back.
				if (!byClient || charged && r.getRefundAmount() > 0) {
					tell(r.getClientUserId(), to -> booking(to, r, key, MailTemplate.BOOKING_CANCELLED,
							byClient ? phrase(to, "atYourRequest") : phrase(to, "by." + r.getCancelledBy()),
							byClient ? "" : phrase(to, "reason", r.getCancellationReason()),
							charged
									? refund(to, r.getRefundAmount(), r.getCurrency()) : phrase(to, "notCharged"))
						.waiting(wait));
				}
				if ((byClient || byAdmin) && providerKnew) {
					tell(r.getProviderUserId(), to -> booking(to, r, key, MailTemplate.BOOKING_CANCELLED_PROVIDER,
							phrase(to, "by." + r.getCancelledBy()),
							byAdmin ? phrase(to, "reason", r.getCancellationReason()) : "").waiting(wait));
				}
			}
			default -> {
				// PENDING_PAYMENT, NO_SHOW: no one is told. COMPLETED: onInvitationDue, a day later.
			}
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onReservationRefunded(ReservationEvents.Refunded event) {
		Reservation r = event.reservation();
		// The total grows with each refund, so each one has a key of its own.
		tell(r.getClientUserId(), to -> NewMail.of("booking-refunded:" + r.getId() + ":" + event.totalRefunded(),
				MailTemplate.BOOKING_REFUNDED, bookingPage(to, r), r.getReference(), r.getSnapshot().title(),
				money(event.amount(), r.getCurrency(), to)));
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onAnswerDue(ReservationEvents.AnswerDue event) {
		Reservation r = event.reservation();
		tell(r.getProviderUserId(), to -> booking(to, r, answerReminderKey(r), MailTemplate.BOOKING_ANSWER_REMINDER,
				when(r, r.getConfirmBy(), to)).expiringAt(r.getConfirmBy()));
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onSessionSoon(ReservationEvents.SessionSoon event) {
		Reservation r = event.reservation();
		tell(r.getClientUserId(), to -> booking(to, r, sessionReminderKey(r), MailTemplate.BOOKING_SESSION_REMINDER,
				Integer.toString(r.getParticipants()), whereToMeet(r, to), phoneToCall(r, to)).expiringAt(r.getStartAt()));
	}

	/** An experience has a meeting point, a workshop an address, a private tour neither. */
	private String whereToMeet(Reservation r, User to) {
		Address a = r.getSnapshot().meetingAddress();
		Stream<String> parts = a != null ? Stream.of(a.fullName(), a.line1(), a.line2(), a.postalCode(), a.city())
				: Stream.of(r.getSnapshot().meetingPoint(), r.getSnapshot().city());
		boolean known = a != null || hasText(r.getSnapshot().meetingPoint());
		return known ? phrase(to, "meetingPoint", parts.filter(MailProducers::hasText).collect(Collectors.joining(", ")))
				: phrase(to, "meetingToAgree");
	}

	/** The provider's own phone, else the one given with the workshop's address. */
	private String phoneToCall(Reservation r, User to) {
		Address a = r.getSnapshot().meetingAddress();
		return users.findById(r.getProviderUserId())
			.map(User::getPhone)
			.filter(MailProducers::hasText)
			.or(() -> Optional.ofNullable(a).map(Address::phone).filter(MailProducers::hasText))
			.map(phone -> phrase(to, "phone", phone))
			.orElse("");
	}

	private static String answerReminderKey(Reservation r) {
		return "booking-answer-reminder:" + r.getId();
	}

	private static String sessionReminderKey(Reservation r) {
		return "booking-session-reminder:" + r.getId();
	}

	private static String bookingKey(Reservation r, ReservationStatus status) {
		return "booking-" + status + ":" + r.getId();
	}

	private NewMail booking(User to, Reservation r, String key, MailTemplate template, String... more) {
		return NewMail.of(key, template, bookingPage(to, r), Stream
			.concat(Stream.of(r.getReference(), r.getSnapshot().title(), when(r, r.getStartAt(), to)), Stream.of(more))
			.toArray(String[]::new));
	}

	private String bookingPage(User to, Reservation r) {
		return page(to, isPartner(to) ? "/reservations/" : "/account/bookings/", r.getId());
	}

	// ── Departures (D-213): the two things a traveller must not miss ─────────

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onDepartureConfirmed(DepartureEvents.Confirmed event) {
		Departure d = event.departure();
		event.userIds()
			.forEach(userId -> tell(userId, to -> departure(to, d, MailTemplate.DEPARTURE_CONFIRMED, d.getMeetingPoint(),
					money(d.getPricePerPerson(), d.getCurrency(), to))));
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onDepartureCancelled(DepartureEvents.Cancelled event) {
		Departure d = event.departure();
		event.userIds()
			.forEach(userId -> tell(userId, to -> departure(to, d, MailTemplate.DEPARTURE_CANCELLED,
					d.getCancelReason() != null ? phrase(to, "reason", d.getCancelReason())
							: phrase(to, "departure." + d.getCancelCause().name()))));
	}

	/** Someone may wait, leave and wait again: {@code at} makes each time its own mail. */
	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onDeparturePlaceFound(DepartureEvents.PlaceFound event) {
		Departure d = event.departure();
		tell(event.userId(), to -> departure("departure-place:" + d.getId() + ":" + event.at().toEpochMilli(), to, d,
				MailTemplate.DEPARTURE_PLACE_FOUND, d.getMeetingPoint(), money(d.getPricePerPerson(), d.getCurrency(), to))
			.expiringAt(d.startAt()));
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onDepartureStillComing(DepartureEvents.StillComing event) {
		Departure d = event.departure();
		tell(event.userId(), to -> departure("departure-coming:" + d.getId() + ":" + event.at().toEpochMilli(), to, d,
				MailTemplate.DEPARTURE_STILL_COMING, d.getMeetingPoint())
			.expiringAt(d.startAt()));
	}

	private NewMail departure(User to, Departure d, MailTemplate template, String... more) {
		return departure("departure-" + d.getStatus() + ":" + d.getId(), to, d, template, more);
	}

	private NewMail departure(String key, User to, Departure d, MailTemplate template, String... more) {
		return NewMail.of(key, template, page(to, "/departures/", d.getId()),
				Stream.concat(
						Stream.of(d.getTitle(),
								phrase(to, "when", MailFormats.date(d.startAt(), MailFormats.MOROCCO, language(to)))),
						Stream.of(more))
					.toArray(String[]::new));
	}

	// ── Travel groups (D-212) ────────────────────────────────────────────────

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onTripRequested(TripEvents.Requested event) {
		trip(event.trip(), event.trip().getOrganiserUserId(), MailTemplate.TRIP_REQUEST, event.request().getId() + ":"
				+ event.request().getStatusAt().toEpochMilli());
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onTripAnswered(TripEvents.Answered event) {
		if (event.status() == TripMemberStatus.MEMBER || event.status() == TripMemberStatus.INVITED) {
			trip(event.trip(), event.userId(), event.status() == TripMemberStatus.MEMBER ? MailTemplate.TRIP_ACCEPTED
					: MailTemplate.TRIP_INVITATION, event.trip().getId());
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onTripChanged(TripEvents.Changed event) {
		TripGroup t = event.trip();
		event.memberUserIds()
			.forEach(userId -> tell(userId, to -> NewMail.of("trip-changed:" + t.getId() + ":" + t.getVersion(),
					MailTemplate.TRIP_CHANGED, page(to, "/community/travel/", t.getId()), t.getTitle(), t.getCity(),
					t.getStartDate().format(DAY), t.getEndDate().format(DAY))));
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onTripClosed(TripEvents.Closed event) {
		event.memberUserIds()
			.forEach(userId -> trip(event.trip(), userId, MailTemplate.TRIP_CLOSED, event.trip().getId()));
	}

	/** {@code what}: made of ids, once per mail. */
	private void trip(TripGroup t, String userId, MailTemplate template, String what) {
		tell(userId, to -> NewMail.of(template.name().toLowerCase(Locale.ROOT).replace('_', '-') + ":" + what, template,
				page(to, "/community/travel/", t.getId()), t.getTitle()));
	}

	// ── Orders ───────────────────────────────────────────────────────────────

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onOrderMoved(OrderEvents.Moved event) {
		Order o = event.order();
		String key = orderKey(o);
		switch (o.getStatus()) {
			case TO_SHIP -> {
				paid(o);
				tell(o.getArtisanUserId(), to -> NewMail.of(key, MailTemplate.ORDER_TO_SHIP, orderPage(to, o),
						o.getReference(), lines(to, o),
						phrase(to, "when", MailFormats.date(o.getShipBy(), MailFormats.MOROCCO, language(to)))));
			}
			case SHIPPED -> tell(o.getClientUserId(), to -> NewMail.of(key, MailTemplate.ORDER_SHIPPED, orderPage(to, o),
					o.getReference(), o.getTrackingNumber(), o.getShipping().carrier()));
			case DELIVERED -> tell(o.getClientUserId(),
					to -> NewMail.of(key, MailTemplate.ORDER_DELIVERED, orderPage(to, o), o.getReference()));
			case DELIVERY_FAILED -> tell(o.getClientUserId(),
					to -> NewMail.of(key, MailTemplate.ORDER_DELIVERY_PROBLEM, orderPage(to, o), o.getReference()));
			case RETURNED -> {
				tell(o.getClientUserId(),
						to -> NewMail.of(key, MailTemplate.ORDER_RETURNED, orderPage(to, o), o.getReference()));
				tell(o.getArtisanUserId(),
						to -> NewMail.of(key, MailTemplate.ORDER_RETURNED_ARTISAN, orderPage(to, o), o.getReference()));
			}
			default -> {
				// AWAITING_PAYMENT and an unpaid checkout that lapsed: nobody to tell. A paid order that is
				// cancelled was told by Cancelling.
			}
		}
	}

	/** One mail for the payment, whichever of its orders tells it first (D-78). */
	private void paid(Order first) {
		tell(first.getClientUserId(), to -> {
			List<Order> all = orders.byCheckout(first.getCheckoutId())
				.stream()
				.filter(o -> o.getStatus() != OrderStatus.CANCELLED)
				.toList();
			String references = all.stream().map(Order::getReference).collect(Collectors.joining(", "));
			String summary = all.stream()
				.map(o -> phrase(to, "order", o.getReference()) + "\n" + lines(to, o) + "\n"
						+ phrase(to, "shipping", money(o.getShippingFee(), o.getCurrency(), to)))
				.collect(Collectors.joining("\n\n"));
			long total = all.stream().mapToLong(Order::getTotal).sum();
			return NewMail.of("orders-paid:" + first.getCheckoutId(), MailTemplate.ORDERS_PAID,
					all.size() == 1 ? orderPage(to, first) : page(to, "/account/orders", ""), references, summary,
					money(total, first.getCurrency(), to));
		});
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onOrderCancelling(OrderEvents.Cancelling event) {
		Order o = event.order();
		String key = orderKey(o);
		boolean byClient = Role.CLIENT.name().equals(o.getCancelledBy());
		boolean byArtisan = Role.ARTISAN.name().equals(o.getCancelledBy());
		boolean late = OrderService.SYSTEM.equals(o.getCancelledBy());
		// The words of a person: the deadline and the client give none.
		String reason = byClient || late ? null : o.getCancellationReason();
		String by = "by." + (byClient || byArtisan || late ? o.getCancelledBy() : "ADMIN");
		if (!byClient || event.refund() > 0) {
			tell(o.getClientUserId(), to -> NewMail
				.of(key, MailTemplate.ORDER_CANCELLED, orderPage(to, o), o.getReference(),
						byClient ? phrase(to, "atYourRequest") : phrase(to, by),
						reason == null ? "" : phrase(to, "reason", reason),
						refund(to, event.refund(), o.getCurrency()))
				.waiting(PAYMENT_WAIT));
		}
		if (!byArtisan) {
			tell(o.getArtisanUserId(), to -> NewMail
				.of(key, MailTemplate.ORDER_CANCELLED_ARTISAN, orderPage(to, o), o.getReference(), phrase(to, by),
						reason == null ? "" : phrase(to, "reason", reason))
				.waiting(PAYMENT_WAIT));
		}
	}

	/** After the refund was accepted: the mail written by {@link #onOrderCancelling} may leave. */
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onOrderMoveFinal(OrderEvents.Moved event) {
		release(orderKey(event.order()));
		withdrawReminder(shipReminderKey(event.order()));
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onShipDue(OrderEvents.ShipDue event) {
		Order o = event.order();
		tell(o.getArtisanUserId(), to -> NewMail
			.of(shipReminderKey(o), MailTemplate.ORDER_SHIP_REMINDER, orderPage(to, o), o.getReference(), lines(to, o),
					phrase(to, "when", MailFormats.date(o.getShipBy(), MailFormats.MOROCCO, language(to))))
			.expiringAt(o.getShipBy()));
	}

	private static String shipReminderKey(Order o) {
		return "order-ship-reminder:" + o.getId();
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onOrderCancellationUndone(OrderEvents.CancellationUndone event) {
		mails.withdraw(orderKey(event.order(), OrderStatus.CANCELLED));
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onOrderRefunded(OrderEvents.Refunded event) {
		if (event.cancellation()) {
			return; // The mail of the cancellation says it.
		}
		Order o = event.order();
		tell(o.getClientUserId(),
				to -> NewMail.of("order-refunded:" + o.getId() + ":" + event.totalRefunded(), MailTemplate.ORDER_REFUNDED,
						orderPage(to, o), o.getReference(), money(event.amount(), o.getCurrency(), to)));
	}

	private static String orderKey(Order o) {
		return orderKey(o, o.getStatus());
	}

	private static String orderKey(Order o, OrderStatus status) {
		return "order-" + status + ":" + o.getId();
	}

	private String orderPage(User to, Order o) {
		return page(to, isPartner(to) ? "/orders/" : "/account/orders/", o.getId());
	}

	/** "2 × Tajine : 700,00 MAD", one line per product. */
	private String lines(User to, Order o) {
		return o.getItems()
			.stream()
			.map(i -> phrase(to, "line", Integer.toString(i.quantity()), i.name(),
					money(i.unitPrice() * i.quantity(), o.getCurrency(), to)))
			.collect(Collectors.joining("\n"));
	}

	// ── Payouts and listings ─────────────────────────────────────────────────

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onPayoutPrepared(PayoutEvents.Prepared event) {
		Payout p = event.payout();
		tell(p.getBeneficiaryUserId(), to -> NewMail.of("payout-prepared:" + p.getId(), MailTemplate.PAYOUT_PREPARED,
				page(to, "/payouts/", p.getId()), money(p.getAmount(), p.getCurrency(), to), p.getReference()));
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onPayoutFailed(PayoutEvents.Failed event) {
		Payout p = event.payout();
		tell(p.getBeneficiaryUserId(),
				to -> NewMail.of("payout-failed:" + p.getId(), MailTemplate.PAYOUT_FAILED, page(to, "/payouts/", p.getId()),
						money(p.getAmount(), p.getCurrency(), to), p.getReference(), p.getFailureReason()));
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onPayoutPaid(PayoutEvents.Paid event) {
		Payout p = event.payout();
		tell(p.getBeneficiaryUserId(), to -> NewMail.of("payout-paid:" + p.getId(), MailTemplate.PAYOUT_PAID,
				page(to, "/payouts/", p.getId()), money(p.getAmount(), p.getCurrency(), to), p.getReference()));
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onPayoutAccountChanged(PayoutEvents.AccountChanged event) {
		PayoutAccount a = event.account();
		tell(a.getUserId(), to -> NewMail.of("payout-account:" + a.getId() + ":" + a.getVersion(),
				MailTemplate.PAYOUT_ACCOUNT_CHANGED, page(to, "/payout-account", ""), a.getRibLast4()));
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onProductModerated(ProductEvents.Moderated event) {
		Product p = event.product();
		listingModerated(() -> artisans.require(p.getArtisanId()).getUserId(), "/products/", p.getId(), p.getVersion(),
				p.getName(), p.getHiddenReason());
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onExperienceModerated(ExperienceEvents.Moderated event) {
		Experience e = event.experience();
		listingModerated(() -> guides.require(e.getGuideId()).getUserId(), "/experiences/", e.getId(), e.getVersion(),
				e.getTitle(), e.getHiddenReason());
	}

	/** {@code hiddenReason} null: it is shown again. Always sent (D-80). */
	private void listingModerated(Supplier<String> owner, String path, String id, Long version, String title,
			String hiddenReason) {
		String key = "listing-moderated:" + id + ":" + version;
		tell(owner, to -> hiddenReason == null
				? NewMail.of(key, MailTemplate.LISTING_SHOWN, page(to, path, id), title)
				: NewMail.of(key, MailTemplate.LISTING_HIDDEN, page(to, path, id), title, hiddenReason));
	}

	// ── What a person can switch off ─────────────────────────────────────────

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onInvitationDue(ReviewEvents.InvitationDue event) {
		tell(event.clientUserId(), to -> {
			String who = name(event.targetUserId()).orElseGet(() -> phrase(to, "someone"));
			return NewMail.of(invitationKey(event.clientId(), event.targetType(), event.targetId()),
					MailTemplate.REVIEW_INVITATION,
					page(to, event.order() ? "/account/orders/" : "/account/bookings/", event.sourceId()),
					phrase(to, event.order() ? "orderReceived" : "sessionOver", event.title()), who);
		});
	}

	private static String invitationKey(String clientId, ProviderType type, String targetId) {
		return "review-invitation:" + clientId + ":" + type + ":" + targetId;
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onReviewReceived(ReviewEvents.Received event) {
		Review r = event.review();
		tell(r.getTargetUserId(), to -> NewMail.of("review-received:" + r.getId(), MailTemplate.REVIEW_RECEIVED,
				page(to, "/reviews", ""), Integer.toString(r.getRating())));
	}

	/** After the commit: an invitation leaving at that very moment must not make the review fail. */
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onReviewSaved(ReviewEvents.Received event) {
		Review r = event.review();
		withdrawReminder(invitationKey(r.getClientId(), r.getTargetType(), r.getTargetId()));
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onMessageSent(MessagingEvents.MessageSent event) {
		if (event.recipientUserId() == null || !event.firstUnread()) {
			return;
		}
		Conversation c = event.conversation();
		Message m = event.message();
		boolean fromSupport = c.getType() == ConversationType.SUPPORT && m.getSenderRole() == Role.SUPPORT;
		tell(event.recipientUserId(), to -> NewMail
			.of(messageKey(c.getId()) + m.getId(), MailTemplate.MESSAGE_RECEIVED, conversationPage(to, c),
					fromSupport ? phrase(to, "support") : name(m.getSenderUserId()).orElseGet(() -> phrase(to, "someone")))
			.waiting(MESSAGE_WAIT));
	}

	/** Nothing depends on it: a mail that stays only says what the person already read. */
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onConversationRead(MessagingEvents.Read event) {
		try {
			mails.withdrawStartingWith(messageKey(event.conversationId()), event.readerUserId());
		}
		catch (RuntimeException ex) {
			log.warn("could not withdraw the mails of the conversation {}: {}", event.conversationId(),
					ex.getClass().getSimpleName());
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	public void onSupportClosed(MessagingEvents.SupportClosed event) {
		Conversation c = event.conversation();
		tell(c.getRequesterUserId(), to -> NewMail.of("support-closed:" + c.getId(), MailTemplate.SUPPORT_CLOSED,
				conversationPage(to, c)));
	}

	private static String messageKey(String conversationId) {
		return "message-received:" + conversationId + ":";
	}

	private String conversationPage(User to, Conversation c) {
		if (to.getRole().isStaff()) {
			return page(to, "/inbox?conversation=", c.getId());
		}
		String space = isPartner(to) ? "" : "/account";
		return c.getType() == ConversationType.SUPPORT ? page(to, space + "/support", "")
				: page(to, space + "/messages?conversation=", c.getId());
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	/**
	 * Writes the mail to this account. A mistake in a mail (a missing word, an unknown account) is logged and
	 * the change goes on without it; a database error goes up, because the transaction is already lost.
	 */
	private void tell(Supplier<String> userId, Function<User, NewMail> mail) {
		String id = null;
		try {
			id = userId.get();
			users.findById(id).ifPresent(to -> mails.write(to, mail.apply(to)));
		}
		catch (DataAccessException | MongoException ex) {
			throw ex;
		}
		catch (RuntimeException ex) {
			log.error("could not write a mail to the account {}", id, ex);
		}
	}

	private void tell(String userId, Function<User, NewMail> mail) {
		tell(() -> userId, mail);
	}

	/** A failure only makes the mail leave later. */
	private void release(String eventKey) {
		try {
			mails.release(eventKey);
		}
		catch (RuntimeException ex) {
			log.warn("could not release the mails of {}: {}", eventKey, ex.getClass().getSimpleName());
		}
	}

	/** What it reminded of is done, or no longer to do: one that has not left does not leave. */
	private void withdrawReminder(String eventKey) {
		try {
			mails.withdraw(eventKey);
		}
		catch (RuntimeException ex) {
			log.warn("could not withdraw the reminder {}: {}", eventKey, ex.getClass().getSimpleName());
		}
	}

	private static boolean hasText(String s) {
		return s != null && !s.isBlank();
	}

	private String page(User to, String path, String id) {
		return links.appOf(to.getRole()) + path + id;
	}

	private static boolean isPartner(User to) {
		return to.getRole() == Role.ARTISAN || to.getRole() == Role.GUIDE;
	}

	private static MailLanguage language(User to) {
		return MailLanguage.of(to.getPreferredLanguage());
	}

	private String phrase(User to, String key, String... values) {
		return words.phrase(language(to), key, values);
	}

	/** What a cancellation gives back of a price that was paid; staff may give nothing. */
	private String refund(User to, long centimes, String currency) {
		return centimes == 0 ? phrase(to, "notRefunded") : phrase(to, "refunded", money(centimes, currency, to));
	}

	private static String money(long centimes, String currency, User to) {
		return MailFormats.money(centimes, currency, language(to));
	}

	private String when(Reservation r, Instant at, User to) {
		ZoneId zone = r.getTimezone() == null ? MailFormats.MOROCCO : ZoneId.of(r.getTimezone());
		String date = MailFormats.date(at, zone, language(to));
		return zone.equals(MailFormats.MOROCCO) ? phrase(to, "when", date) : date;
	}

	private Optional<String> name(String userId) {
		return users.findById(userId)
			.map(u -> Stream.of(u.getFirstName(), u.getLastName())
				.filter(part -> part != null && !part.isBlank())
				.collect(Collectors.joining(" ")))
			.filter(name -> !name.isEmpty());
	}
}
