package ma.marocsphere.modules.notifications.services;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.bookings.events.ReservationEvents;
import ma.marocsphere.modules.bookings.models.Reservation;
import ma.marocsphere.modules.bookings.models.ReservationStatus;
import ma.marocsphere.modules.catalog.events.ProductEvents;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.community.events.CommunityEvents;
import ma.marocsphere.modules.community.models.Post;
import ma.marocsphere.modules.experiences.events.ExperienceEvents;
import ma.marocsphere.modules.experiences.models.Experience;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.messaging.events.MessagingEvents;
import ma.marocsphere.modules.messaging.models.Conversation;
import ma.marocsphere.modules.messaging.models.ConversationType;
import ma.marocsphere.modules.messaging.models.Message;
import ma.marocsphere.modules.notifications.models.NotificationKind;
import ma.marocsphere.modules.orders.events.OrderEvents;
import ma.marocsphere.modules.orders.models.Order;
import ma.marocsphere.modules.orders.models.OrderStatus;
import ma.marocsphere.modules.payouts.events.PayoutEvents;
import ma.marocsphere.modules.payouts.models.Payout;
import ma.marocsphere.modules.payouts.models.PayoutAccount;
import ma.marocsphere.modules.reports.events.ReportEvents;
import ma.marocsphere.modules.reports.models.ReportAction;
import ma.marocsphere.modules.reports.models.ReportCase;
import ma.marocsphere.modules.reviews.events.ReviewEvents;
import ma.marocsphere.modules.reviews.models.Review;
import ma.marocsphere.modules.departures.events.DepartureEvents;
import ma.marocsphere.modules.departures.models.CancelCause;
import ma.marocsphere.modules.departures.models.Departure;
import ma.marocsphere.modules.trips.events.TripEvents;
import ma.marocsphere.modules.trips.models.TripGroup;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Turns what bookings, orders and reviews tell into notifications (3.6, D-56). A notification that cannot
 * be written is logged and dropped: it never undoes the booking or the review, so it is written once
 * the change is committed. The mails are {@link MailProducers}'s.
 *
 * <p>Who hears what:
 * <ul>
 *   <li>paid → the provider must answer ({@code PROVIDER_BOOKING_TO_ANSWER});</li>
 *   <li>accepted, rejected → the client;</li>
 *   <li>not answered in time → both (an unpaid booking that expires tells no one);</li>
 *   <li>cancelled → the other side, both when MarocSphere cancels; the provider only once they
 *       had seen the booking (paid);</li>
 *   <li>completed → the client, invited to review; a no-show tells no one;</li>
 *   <li>a first review → the artisan or guide (an edit does not).</li>
 *   <li>a message → whoever reads the other side, only when they had read everything before it;
 *       a support request nobody took tells no agent (they watch the queue);</li>
 *   <li>support closed the conversation → the user;</li>
 *   <li>money given back after the booking closed → the client (3.12);</li>
 *   <li>a payout sent → the artisan or guide; their bank account saved → them (3.12);</li>
 *   <li>orders (3.13): paid → the client and the artisan (to ship); shipped, delivered (an
 *       invitation to review), a delivery problem → the client; back with the artisan → both;
 *       cancelled after payment → the other side (both when MarocSphere or the deadline did);
 *       an unpaid checkout that lapses tells no one; money given back without a cancellation →
 *       the client;</li>
 *   <li>staff hide a product or an experience, change the reason or show it again → its artisan
 *       or guide (P1.9), unless their account is closed.</li>
 *   <li>a deadline is near (P2.6): a booking to answer, an order to ship → the provider; a session
 *       tomorrow → the client. The invitation to review a day later is a mail only;</li>
 *   <li>a payout is prepared, or its transfer failed → the artisan or guide (P2.6);</li>
 *   <li>staff decided about a report → everyone who reported the item, unless their account is closed (P3.4);</li>
 *   <li>a post is hidden, by staff or by its reports, or shown again → its author (P6.1). A like tells no one.</li>
 *   <li>a travel group: a request → its organiser; the answer, an invitation, a removal → the person; the first unread
 *   message → each member (D-212).</li>
 * </ul>
 */
@Component
public class NotificationProducers {

	private static final Logger log = LoggerFactory.getLogger(NotificationProducers.class);

	static final String RESERVATION = "RESERVATION";
	static final String REVIEW = "REVIEW";
	static final String CONVERSATION = "CONVERSATION";
	static final String PAYOUT = "PAYOUT";
	static final String PAYOUT_ACCOUNT = "PAYOUT_ACCOUNT";
	static final String ORDER = "ORDER";
	static final String PRODUCT = "PRODUCT";
	static final String EXPERIENCE = "EXPERIENCE";
	static final String POST = "POST";
	static final String TRIP = "TRIP";

	static final String DEPARTURE = "DEPARTURE";

	private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm", Locale.FRENCH);

	private final NotificationService notifications;
	private final UserService users;
	private final ArtisanService artisans;
	private final GuideService guides;

	public NotificationProducers(NotificationService notifications, UserService users, ArtisanService artisans,
			GuideService guides) {
		this.notifications = notifications;
		this.users = users;
		this.artisans = artisans;
		this.guides = guides;
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onReservationMoved(ReservationEvents.Moved event) {
		try {
			reservationMoved(event.reservation(), event.from());
		}
		catch (RuntimeException ex) {
			log.error("could not notify {} → {} on {}: {}", event.from(), event.reservation().getStatus(),
					event.reservation().getReference(), ex.toString());
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onAnswerDue(ReservationEvents.AnswerDue event) {
		Reservation r = event.reservation();
		try {
			provider(r, NotificationKind.PROVIDER_BOOKING_REMINDER, "Réservation à confirmer",
					"La réservation " + r.getReference() + " attend votre réponse. Elle expire le "
							+ when(r, r.getConfirmBy()) + ".");
		}
		catch (RuntimeException ex) {
			log.error("could not remind to answer {}: {}", r.getReference(), ex.toString());
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onSessionSoon(ReservationEvents.SessionSoon event) {
		Reservation r = event.reservation();
		try {
			Map<String, Object> data = data(r);
			// Not the phone: it is on the booking's page, and would stay here after its owner changed it.
			putIfSet(data, "meetingPoint", r.getSnapshot().meetingPoint());
			notifications.send(r.getClientUserId(), NotificationKind.CLIENT_BOOKING_REMINDER, "Votre séance approche",
					"« " + r.getSnapshot().title() + " » commence le " + when(r, r.getStartAt())
							+ ". Les détails sont sur la page de la réservation.",
					data, RESERVATION, r.getId());
		}
		catch (RuntimeException ex) {
			log.error("could not remind of the session {}: {}", r.getReference(), ex.toString());
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onReviewReceived(ReviewEvents.Received event) {
		Review r = event.review();
		try {
			Map<String, Object> data = new LinkedHashMap<>();
			data.put("reviewId", r.getId());
			data.put("rating", r.getRating());
			notifications.send(r.getTargetUserId(), NotificationKind.PROVIDER_REVIEW_RECEIVED, "Nouvel avis",
					"Un client vous a donné " + r.getRating() + "/5.", data, REVIEW, r.getId());
		}
		catch (RuntimeException ex) {
			log.error("could not notify the review {}: {}", r.getId(), ex.toString());
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onMessageSent(MessagingEvents.MessageSent event) {
		if (event.recipientUserId() == null || !event.firstUnread()) {
			return;
		}
		Conversation c = event.conversation();
		Message m = event.message();
		try {
			boolean fromSupport = c.getType() == ConversationType.SUPPORT
					&& m.getSenderRole() == Role.SUPPORT;
			String sender = fromSupport ? "Le support MarocSphere" : name(m.getSenderUserId());
			Map<String, Object> data = new LinkedHashMap<>();
			data.put("conversationId", c.getId());
			data.put("conversationType", c.getType().name());
			data.put("messageId", m.getId());
			data.put("senderRole", m.getSenderRole().name());
			putIfSet(data, "senderName", fromSupport ? null : sender);
			data.put("preview", c.getLastMessagePreview());
			notifications.send(event.recipientUserId(), NotificationKind.MESSAGE_RECEIVED, "Nouveau message",
					(sender == null ? "Nouveau message" : sender) + " : " + c.getLastMessagePreview(), data, CONVERSATION,
					c.getId());
		}
		catch (RuntimeException ex) {
			log.error("could not notify the message {}: {}", m.getId(), ex.toString());
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onSupportClosed(MessagingEvents.SupportClosed event) {
		Conversation c = event.conversation();
		try {
			Map<String, Object> data = new LinkedHashMap<>();
			data.put("conversationId", c.getId());
			notifications.send(c.getRequesterUserId(), NotificationKind.SUPPORT_CONVERSATION_CLOSED,
					"Demande d'assistance clôturée",
					"Le support a clôturé votre demande. Écrivez-nous à nouveau si besoin.", data, CONVERSATION, c.getId());
		}
		catch (RuntimeException ex) {
			log.error("could not notify the closing of {}: {}", c.getId(), ex.toString());
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onReservationRefunded(ReservationEvents.Refunded event) {
		Reservation r = event.reservation();
		try {
			Map<String, Object> data = new LinkedHashMap<>();
			data.put("reservationId", r.getId());
			data.put("reference", r.getReference());
			data.put("amount", event.amount());
			data.put("totalRefunded", event.totalRefunded());
			data.put("currency", r.getCurrency());
			notifications.send(r.getClientUserId(), NotificationKind.CLIENT_BOOKING_REFUNDED, "Remboursement",
					"MarocSphere vous a remboursé " + money(event.amount(), r.getCurrency()) + " pour la réservation "
							+ r.getReference() + ".",
					data, RESERVATION, r.getId());
		}
		catch (RuntimeException ex) {
			log.error("could not notify the refund of {}: {}", r.getReference(), ex.toString());
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onOrderMoved(OrderEvents.Moved event) {
		Order o = event.order();
		try {
			orderMoved(o, event.from());
		}
		catch (RuntimeException ex) {
			log.error("could not notify {} → {} on {}: {}", event.from(), o.getStatus(), o.getReference(), ex.toString());
		}
	}

	private void orderMoved(Order o, OrderStatus from) {
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("orderId", o.getId());
		data.put("reference", o.getReference());
		data.put("status", o.getStatus().name());
		switch (o.getStatus()) {
			case TO_SHIP -> {
				putIfSet(data, "shipBy", o.getShipBy());
				notifications.send(o.getClientUserId(), NotificationKind.CLIENT_ORDER_PAID, "Commande payée",
						"Votre paiement pour la commande " + o.getReference() + " est confirmé.", data, ORDER, o.getId());
				if (o.getArtisanUserId() != null) {
					notifications.send(o.getArtisanUserId(), NotificationKind.PROVIDER_ORDER_TO_SHIP, "Commande à expédier",
							"Nouvelle commande " + o.getReference() + " à expédier avant le "
									+ WHEN.format(o.getShipBy().atZone(ZoneId.of("Africa/Casablanca"))) + ".",
							data, ORDER, o.getId());
				}
			}
			case SHIPPED -> {
				putIfSet(data, "trackingNumber", o.getTrackingNumber());
				putIfSet(data, "carrier", o.getShipping() == null ? null : o.getShipping().carrier());
				notifications.send(o.getClientUserId(), NotificationKind.CLIENT_ORDER_SHIPPED, "Commande expédiée",
						"Votre commande " + o.getReference() + " est en route (suivi " + o.getTrackingNumber() + ").", data,
						ORDER, o.getId());
			}
			case DELIVERED -> notifications.send(o.getClientUserId(), NotificationKind.CLIENT_ORDER_DELIVERED,
					"Commande livrée", "Votre commande " + o.getReference() + " a été livrée. Donnez votre avis sur l'artisan.",
					data, ORDER, o.getId());
			case DELIVERY_FAILED -> notifications.send(o.getClientUserId(), NotificationKind.CLIENT_ORDER_DELIVERY_PROBLEM,
					"Problème de livraison", "Le transporteur signale un problème de livraison pour la commande "
							+ o.getReference() + ".",
					data, ORDER, o.getId());
			case RETURNED -> {
				notifications.send(o.getClientUserId(), NotificationKind.CLIENT_ORDER_DELIVERY_PROBLEM, "Colis retourné",
						"Le colis de la commande " + o.getReference() + " est retourné à l'artisan. Le support vous contactera.",
						data, ORDER, o.getId());
				if (o.getArtisanUserId() != null) {
					notifications.send(o.getArtisanUserId(), NotificationKind.PROVIDER_ORDER_RETURNED, "Colis retourné",
							"Le colis de la commande " + o.getReference() + " vous est retourné.", data, ORDER, o.getId());
				}
			}
			case CANCELLED -> {
				if (o.getPaidAt() == null) {
					return; // An unpaid checkout that lapsed: nobody to tell.
				}
				String by = o.getCancelledBy();
				putIfSet(data, "cancelledBy", by);
				putIfSet(data, "reason", o.getCancellationReason());
				boolean byClient = Role.CLIENT.name().equals(by);
				boolean byArtisan = Role.ARTISAN.name().equals(by);
				if (!byClient) {
					notifications.send(o.getClientUserId(), NotificationKind.CLIENT_ORDER_CANCELLED, "Commande annulée",
							"La commande " + o.getReference() + " a été annulée. Le montant payé vous est remboursé.", data,
							ORDER, o.getId());
				}
				if (!byArtisan && o.getArtisanUserId() != null) {
					notifications.send(o.getArtisanUserId(), NotificationKind.PROVIDER_ORDER_CANCELLED, "Commande annulée",
							"La commande " + o.getReference() + " a été annulée : ne l'expédiez pas.", data, ORDER, o.getId());
				}
			}
			default -> {
				// AWAITING_PAYMENT: nothing to say.
			}
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onShipDue(OrderEvents.ShipDue event) {
		Order o = event.order();
		try {
			Map<String, Object> data = new LinkedHashMap<>();
			data.put("orderId", o.getId());
			data.put("reference", o.getReference());
			data.put("status", o.getStatus().name());
			putIfSet(data, "shipBy", o.getShipBy());
			notifications.send(o.getArtisanUserId(), NotificationKind.PROVIDER_ORDER_REMINDER, "Commande à expédier",
					"Expédiez la commande " + o.getReference() + " avant le "
							+ WHEN.format(o.getShipBy().atZone(ZoneId.of("Africa/Casablanca"))) + ", sinon elle est annulée.",
					data, ORDER, o.getId());
		}
		catch (RuntimeException ex) {
			log.error("could not remind to ship {}: {}", o.getReference(), ex.toString());
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onOrderRefunded(OrderEvents.Refunded event) {
		Order o = event.order();
		if (event.cancellation()) {
			return; // The cancellation notice says it.
		}
		try {
			Map<String, Object> data = new LinkedHashMap<>();
			data.put("orderId", o.getId());
			data.put("reference", o.getReference());
			data.put("amount", event.amount());
			data.put("totalRefunded", event.totalRefunded());
			data.put("currency", o.getCurrency());
			notifications.send(o.getClientUserId(), NotificationKind.CLIENT_ORDER_REFUNDED, "Remboursement",
					"MarocSphere vous a remboursé " + money(event.amount(), o.getCurrency()) + " pour la commande "
							+ o.getReference() + ".",
					data, ORDER, o.getId());
		}
		catch (RuntimeException ex) {
			log.error("could not notify the refund of {}: {}", o.getReference(), ex.toString());
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onPayoutPrepared(PayoutEvents.Prepared event) {
		Payout p = event.payout();
		payout(p, NotificationKind.PROVIDER_PAYOUT_PREPARED, "Virement en préparation",
				"Un virement de " + money(p.getAmount(), p.getCurrency()) + " est en préparation (" + p.getReference() + ").");
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onPayoutPaid(PayoutEvents.Paid event) {
		Payout p = event.payout();
		payout(p, NotificationKind.PROVIDER_PAYOUT_PAID, "Virement envoyé", "Un virement de "
				+ money(p.getAmount(), p.getCurrency()) + " vous a été envoyé (" + p.getReference() + ").");
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onPayoutFailed(PayoutEvents.Failed event) {
		Payout p = event.payout();
		payout(p, NotificationKind.PROVIDER_PAYOUT_FAILED, "Virement non abouti",
				"Le virement de " + money(p.getAmount(), p.getCurrency()) + " (" + p.getReference() + ") n'a pas abouti : "
						+ p.getFailureReason() + ". Vérifiez votre compte bancaire.");
	}

	private void payout(Payout p, NotificationKind kind, String title, String message) {
		try {
			Map<String, Object> data = new LinkedHashMap<>();
			data.put("payoutId", p.getId());
			data.put("reference", p.getReference());
			data.put("amount", p.getAmount());
			data.put("currency", p.getCurrency());
			putIfSet(data, "reason", p.getFailureReason());
			notifications.send(p.getBeneficiaryUserId(), kind, title, message, data, PAYOUT, p.getId());
		}
		catch (RuntimeException ex) {
			log.error("could not notify the payout {}: {}", p.getReference(), ex.toString());
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onPayoutAccountChanged(PayoutEvents.AccountChanged event) {
		PayoutAccount a = event.account();
		try {
			Map<String, Object> data = new LinkedHashMap<>();
			data.put("first", event.first());
			data.put("ribLast4", a.getRibLast4());
			notifications.send(a.getUserId(), NotificationKind.PAYOUT_ACCOUNT_CHANGED,
					event.first() ? "Compte de versement enregistré" : "Compte de versement modifié",
					"Vos virements iront sur le compte se terminant par " + data.get("ribLast4")
							+ ". Si ce n'est pas vous, contactez le support.",
					data, PAYOUT_ACCOUNT, a.getId());
		}
		catch (RuntimeException ex) {
			log.error("could not notify the payout account change of {}: {}", a.getUserId(), ex.toString());
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onProductModerated(ProductEvents.Moderated event) {
		Product p = event.product();
		try {
			listingModerated(artisans.require(p.getArtisanId()).getUserId(), PRODUCT, p.getId(), p.getName(),
					p.getHiddenReason());
		}
		catch (RuntimeException ex) {
			log.error("could not notify the moderation of the product {}: {}", p.getId(), ex.toString());
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onExperienceModerated(ExperienceEvents.Moderated event) {
		Experience e = event.experience();
		try {
			listingModerated(guides.require(e.getGuideId()).getUserId(), EXPERIENCE, e.getId(), e.getTitle(),
					e.getHiddenReason());
		}
		catch (RuntimeException ex) {
			log.error("could not notify the moderation of the experience {}: {}", e.getId(), ex.toString());
		}
	}

	/** {@code hiddenReason} null: it is shown again. */
	private void listingModerated(String userId, String type, String id, String title, String hiddenReason) {
		if (users.findById(userId).map(User::getStatus).orElse(UserStatus.CLOSED) == UserStatus.CLOSED) {
			return;
		}
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("listingType", type);
		data.put("listingId", id);
		data.put("title", title);
		putIfSet(data, "reason", hiddenReason);
		String what = "« " + title + " »";
		if (hiddenReason != null) {
			notifications.send(userId, NotificationKind.PROVIDER_LISTING_HIDDEN, "Annonce masquée",
					"MarocSphere a masqué " + what + " : " + hiddenReason, data, type, id);
		}
		else {
			notifications.send(userId, NotificationKind.PROVIDER_LISTING_SHOWN, "Annonce rétablie",
					"MarocSphere a rétabli " + what + ".", data, type, id);
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onPostModerated(CommunityEvents.PostModerated event) {
		Post p = event.post();
		try {
			Map<String, Object> data = new LinkedHashMap<>();
			data.put("postId", p.getId());
			if (!p.isHidden()) {
				notifications.send(p.getAuthorUserId(), NotificationKind.CLIENT_POST_SHOWN, "Publication rétablie",
						"Votre publication est de nouveau visible.", data, POST, p.getId());
				return;
			}
			data.put("automatic", p.isHiddenAutomatically());
			putIfSet(data, "reason", p.getHiddenReason());
			notifications.send(p.getAuthorUserId(), NotificationKind.CLIENT_POST_HIDDEN, "Publication masquée",
					p.isHiddenAutomatically()
							? "Plusieurs personnes ont signalé votre publication : elle est masquée le temps que nous la vérifiions."
							: "MarocSphere a masqué votre publication : " + p.getHiddenReason(),
					data, POST, p.getId());
		}
		catch (RuntimeException ex) {
			log.error("could not notify the moderation of the post {}: {}", p.getId(), ex.toString());
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onTripRequested(TripEvents.Requested event) {
		TripGroup t = event.trip();
		trip(t, t.getOrganiserUserId(), NotificationKind.TRIP_REQUEST_RECEIVED, "Demande pour votre groupe",
				"Une personne demande à rejoindre « " + t.getTitle() + " ».");
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onTripAnswered(TripEvents.Answered event) {
		String title = "« " + event.trip().getTitle() + " »";
		switch (event.status()) {
			case MEMBER -> trip(event.trip(), event.userId(), NotificationKind.TRIP_REQUEST_ACCEPTED, "Vous êtes du voyage",
					"Vous faites maintenant partie du groupe " + title + ".");
			case DECLINED -> trip(event.trip(), event.userId(), NotificationKind.TRIP_REQUEST_DECLINED,
					"Demande non retenue", "Votre demande pour le groupe " + title + " n'a pas été retenue.");
			case INVITED -> trip(event.trip(), event.userId(), NotificationKind.TRIP_INVITATION,
					"Un groupe vous est proposé", "MarocSphere vous propose de rejoindre le groupe " + title + ".");
			case REMOVED -> trip(event.trip(), event.userId(), NotificationKind.TRIP_MEMBER_REMOVED,
					"Vous n'êtes plus dans le groupe", "Vous ne faites plus partie du groupe " + title + ".");
			case REQUESTED, LEFT -> {
			}
		}
	}

	/** Who wrote is not said: the discussion is private, a notification is read over a shoulder. */
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onTripMessage(TripEvents.MessageSent event) {
		for (String userId : event.firstUnreadUserIds()) {
			trip(event.trip(), userId, NotificationKind.TRIP_MESSAGE_RECEIVED, "Nouveau message du groupe",
					"Nouveau message dans « " + event.trip().getTitle() + " ».");
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onTripModerated(TripEvents.Moderated event) {
		TripGroup t = event.trip();
		for (String userId : event.memberUserIds()) {
			if (t.isHidden()) {
				trip(t, userId, NotificationKind.TRIP_HIDDEN, "Groupe masqué",
						"MarocSphere a masqué le groupe « " + t.getTitle() + " » : " + t.getHiddenReason());
			}
			else {
				trip(t, userId, NotificationKind.TRIP_SHOWN, "Groupe rétabli",
						"Le groupe « " + t.getTitle() + " » est de nouveau visible.");
			}
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onTripChanged(TripEvents.Changed event) {
		for (String userId : event.memberUserIds()) {
			trip(event.trip(), userId, NotificationKind.TRIP_CHANGED, "Le voyage a changé",
					"La ville ou les dates de « " + event.trip().getTitle() + " » ont changé : dites si vous venez toujours.");
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onTripClosed(TripEvents.Closed event) {
		for (String userId : event.memberUserIds()) {
			trip(event.trip(), userId, NotificationKind.TRIP_CLOSED, "Groupe fermé",
					"L'organisateur a fermé le groupe « " + event.trip().getTitle() + " ».");
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onTripMemberLeft(TripEvents.MemberLeft event) {
		trip(event.trip(), event.trip().getOrganiserUserId(), NotificationKind.TRIP_MEMBER_LEFT, "Un départ du groupe",
				"Une personne a quitté le groupe « " + event.trip().getTitle() + " ».");
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onTripGiven(TripEvents.Given event) {
		trip(event.trip(), event.trip().getOrganiserUserId(), NotificationKind.TRIP_ORGANISER_GIVEN,
				"Vous organisez le groupe", "Le groupe « " + event.trip().getTitle() + " » est maintenant à vous.");
	}

	// ── Departures (D-213). A cooperative has no account: staff read its departures in the admin ──

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onDepartureJoined(DepartureEvents.Joined event) {
		departure(event.departure(), event.departure().getHostUserId(), NotificationKind.PROVIDER_DEPARTURE_JOINED,
				"Nouvelle inscription", "Une nouvelle inscription pour « " + event.departure().getTitle() + " ».",
				event.people());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onDepartureApproved(DepartureEvents.Approved event) {
		departure(event.departure(), event.departure().getHostUserId(), NotificationKind.PROVIDER_DEPARTURE_APPROVED,
				"Départ en ligne", "Votre départ « " + event.departure().getTitle() + " » est sur le site.", null);
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onDepartureLeft(DepartureEvents.Left event) {
		departure(event.departure(), event.departure().getHostUserId(), NotificationKind.PROVIDER_DEPARTURE_LEFT,
				"Désistement", "Une inscription est annulée pour « " + event.departure().getTitle() + " ».", event.people());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onDepartureRemoved(DepartureEvents.Removed event) {
		departure(event.departure(), event.userId(), NotificationKind.CLIENT_DEPARTURE_REMOVED,
				"Vous n'êtes plus inscrit", "Vous ne faites plus partie du départ « " + event.departure().getTitle() + " ».",
				null);
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onDeparturePlaceFound(DepartureEvents.PlaceFound event) {
		departure(event.departure(), event.userId(), NotificationKind.CLIENT_DEPARTURE_PLACE_FOUND, "Une place pour vous",
				"Une place s'est libérée : vous êtes inscrit au départ « " + event.departure().getTitle() + " ».", null);
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onDepartureStillComing(DepartureEvents.StillComing event) {
		departure(event.departure(), event.userId(), NotificationKind.CLIENT_DEPARTURE_STILL_COMING, "Venez-vous toujours ?",
				"Le départ « " + event.departure().getTitle() + " » approche. Dites à l'organisateur si vous venez.", null);
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onDepartureConfirmed(DepartureEvents.Confirmed event) {
		Departure d = event.departure();
		String message = "Le départ « " + d.getTitle() + " » est garanti.";
		for (String userId : event.userIds()) {
			departure(d, userId, NotificationKind.CLIENT_DEPARTURE_CONFIRMED, "Départ garanti", message, null);
		}
		if (!event.byHost()) {
			departure(d, d.getHostUserId(), NotificationKind.PROVIDER_DEPARTURE_CONFIRMED, "Départ garanti", message, null);
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onDepartureCancelled(DepartureEvents.Cancelled event) {
		Departure d = event.departure();
		String message = "Le départ « " + d.getTitle() + " » est annulé."
				+ (d.getCancelReason() == null ? "" : " " + d.getCancelReason());
		for (String userId : event.userIds()) {
			departure(d, userId, NotificationKind.CLIENT_DEPARTURE_CANCELLED, "Départ annulé", message, null);
		}
		if (d.getCancelCause() != CancelCause.HOST && d.getCancelCause() != CancelCause.HOST_LEFT) {
			departure(d, d.getHostUserId(), NotificationKind.PROVIDER_DEPARTURE_CANCELLED, "Départ annulé", message, null);
		}
	}

	private void departure(Departure d, String userId, NotificationKind kind, String title, String message,
			Integer people) {
		if (userId == null) {
			return;
		}
		try {
			Map<String, Object> data = new LinkedHashMap<>();
			data.put("departureId", d.getId());
			data.put("departureTitle", d.getTitle());
			data.put("startAt", d.startAt().toString());
			data.put("meetingPoint", d.getMeetingPoint());
			putIfSet(data, "people", people);
			if (d.getCancelCause() != null) {
				data.put("cause", d.getCancelCause().name());
				putIfSet(data, "reason", d.getCancelReason());
			}
			notifications.send(userId, kind, title, message, data, DEPARTURE, d.getId());
		}
		catch (RuntimeException ex) {
			log.error("could not notify {} for the departure {}: {}", kind, d.getId(), ex.toString());
		}
	}

	private void trip(TripGroup t, String userId, NotificationKind kind, String title, String message) {
		try {
			Map<String, Object> data = new LinkedHashMap<>();
			data.put("tripId", t.getId());
			data.put("tripTitle", t.getTitle());
			if (kind == NotificationKind.TRIP_HIDDEN) {
				putIfSet(data, "reason", t.getHiddenReason());
			}
			notifications.send(userId, kind, title, message, data, TRIP, t.getId());
		}
		catch (RuntimeException ex) {
			log.error("could not notify {} for the travel group {}: {}", kind, t.getId(), ex.toString());
		}
	}

	/** Never which action was taken, nor anything about the person reported. */
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onReportDecided(ReportEvents.Decided event) {
		ReportCase c = event.reportCase();
		boolean acted = c.getDecision().action() != ReportAction.DISMISSED;
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("outcome", acted ? "ACTION_TAKEN" : "NO_PROBLEM_FOUND");
		data.put("itemType", c.getItemType().name());
		data.put("itemId", c.getItemId());
		putIfSet(data, "conversationId", c.getConversationId());
		String message = acted ? "Merci pour votre signalement : nous avons pris des mesures."
				: "Merci pour votre signalement : nous n'avons pas trouvé de problème.";
		for (User reporter : users.findByIds(c.getReports().stream().map(ReportCase.Report::reporterUserId).toList())
			.values()) {
			if (reporter.getStatus() == UserStatus.CLOSED) {
				continue;
			}
			try {
				notifications.send(reporter.getId(), NotificationKind.REPORT_DECIDED, "Votre signalement", message, data,
						c.getItemType().name(), c.getItemId());
			}
			catch (RuntimeException ex) {
				log.error("could not tell user {} the outcome of the report case {}: {}", reporter.getId(), c.getId(),
						ex.toString());
			}
		}
	}

	/** 12345 MAD centimes → "123,45 MAD". */
	static String money(long centimes, String currency) {
		return String.format(Locale.FRENCH, "%d,%02d %s", centimes / 100, Math.abs(centimes % 100),
				currency == null ? "" : currency).strip();
	}

	private String name(String userId) {
		User u = userId == null ? null : users.findById(userId).orElse(null);
		if (u == null || (u.getFirstName() == null && u.getLastName() == null)) {
			return null;
		}
		return ((u.getFirstName() == null ? "" : u.getFirstName()) + " "
				+ (u.getLastName() == null ? "" : u.getLastName())).strip();
	}

	private void reservationMoved(Reservation r, ReservationStatus from) {
		boolean providerKnew = from == ReservationStatus.AWAITING_CONFIRMATION || from == ReservationStatus.CONFIRMED;
		String title = r.getSnapshot().title();
		String what = r.getReference() + " pour « " + title + " » du " + when(r, r.getStartAt());
		switch (r.getStatus()) {
			case AWAITING_CONFIRMATION -> provider(r, NotificationKind.PROVIDER_BOOKING_TO_ANSWER,
					"Nouvelle réservation à confirmer",
					"Réservation " + what + " (" + r.getParticipants() + " pers.). Répondez avant le "
							+ when(r, r.getConfirmBy()) + ", sinon elle expire.");
			case CONFIRMED -> client(r, NotificationKind.CLIENT_BOOKING_CONFIRMED, "Réservation confirmée",
					"Votre réservation " + what + " est confirmée.");
			case REJECTED -> client(r, NotificationKind.CLIENT_BOOKING_REJECTED, "Réservation refusée",
					"Votre réservation " + what + " a été refusée : " + r.getRejectionReason()
							+ ". Aucun montant n'a été débité.");
			case EXPIRED -> {
				if (from == ReservationStatus.AWAITING_CONFIRMATION) {
					client(r, NotificationKind.CLIENT_BOOKING_EXPIRED, "Réservation expirée",
							"Votre réservation " + what + " n'a pas été confirmée à temps. Aucun montant n'a été débité.");
					provider(r, NotificationKind.PROVIDER_BOOKING_EXPIRED, "Réservation expirée",
							"La réservation " + what + " a expiré sans réponse de votre part.");
				}
			}
			case CANCELLED -> {
				String by = r.getCancelledBy();
				boolean byClient = "CLIENT".equals(by);
				boolean byAdmin = "ADMIN".equals(by);
				if (!byClient) {
					client(r, NotificationKind.CLIENT_BOOKING_CANCELLED, "Réservation annulée",
							"Votre réservation " + what + " a été annulée" + (byAdmin ? " par MarocSphere" : "") + " : "
									+ r.getCancellationReason() + "."
									+ (from == ReservationStatus.CONFIRMED ? " Vous serez remboursé intégralement."
											: " Aucun montant n'a été débité."));
				}
				if ((byClient || byAdmin) && providerKnew) {
					provider(r, NotificationKind.PROVIDER_BOOKING_CANCELLED, "Réservation annulée",
							"La réservation " + what + " a été annulée " + (byAdmin
									? "par MarocSphere : " + r.getCancellationReason() + "."
									: "par le client."));
				}
			}
			case COMPLETED -> client(r, NotificationKind.CLIENT_BOOKING_COMPLETED, "Comment s'est passée votre séance ?",
					"Donnez votre avis sur « " + title + " » : il aide les autres voyageurs.");
			default -> {
				// PENDING_PAYMENT, NO_SHOW: no one is told.
			}
		}
	}

	private void client(Reservation r, NotificationKind kind, String title, String message) {
		notifications.send(r.getClientUserId(), kind, title, message, data(r), RESERVATION, r.getId());
	}

	private void provider(Reservation r, NotificationKind kind, String title, String message) {
		notifications.send(r.getProviderUserId(), kind, title, message, data(r), RESERVATION, r.getId());
	}

	/** What a frontend needs to write the text itself. */
	private static Map<String, Object> data(Reservation r) {
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("reference", r.getReference());
		data.put("offeringType", r.getOfferingType().name());
		data.put("offeringId", r.getOfferingId());
		data.put("title", r.getSnapshot().title());
		data.put("providerType", r.getProviderType().name());
		data.put("providerId", r.getProviderId());
		data.put("startAt", r.getStartAt().toString());
		data.put("timezone", r.getTimezone());
		data.put("participants", r.getParticipants());
		putIfSet(data, "confirmBy", r.getConfirmBy());
		putIfSet(data, "reason", r.getStatus() == ReservationStatus.REJECTED ? r.getRejectionReason()
				: r.getCancellationReason());
		putIfSet(data, "cancelledBy", r.getCancelledBy());
		putIfSet(data, "refundAmount", r.getRefundAmount());
		if (r.getRefundAmount() != null) {
			data.put("currency", r.getCurrency());
		}
		return data;
	}

	private static void putIfSet(Map<String, Object> data, String key, Object value) {
		if (value != null) {
			data.put(key, value instanceof Instant i ? i.toString() : value);
		}
	}

	private static String when(Reservation r, Instant at) {
		ZoneId zone = r.getTimezone() == null ? ZoneId.of("Africa/Casablanca") : ZoneId.of(r.getTimezone());
		return WHEN.format(at.atZone(zone));
	}
}
