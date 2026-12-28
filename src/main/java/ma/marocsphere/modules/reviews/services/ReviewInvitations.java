package ma.marocsphere.modules.reviews.services;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import ma.marocsphere.core.reminders.Reminders;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.bookings.services.ReservationService;
import ma.marocsphere.modules.orders.services.OrderService;
import ma.marocsphere.modules.reviews.events.ReviewEvents;
import ma.marocsphere.modules.reviews.repositories.ReviewRepository;
import ma.marocsphere.modules.users.models.EmailTopic;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.stereotype.Service;

/**
 * Invites a client to review an artisan or a guide (P2.6, D-90): a day after a booking was completed or an
 * order delivered, once for each artisan or guide, and not when the client reviewed them already or their
 * account is closed. A client who cannot get the mail now (switched off, suspended) is not counted as invited.
 */
@Service
public class ReviewInvitations {

	static final Duration AFTER = Duration.ofDays(1);

	/** What is older is not asked about any more: the jobs were off, or it was before the invitations existed. */
	static final Duration NOT_OLDER_THAN = Duration.ofDays(7);

	private final ReservationService reservations;
	private final OrderService orders;
	private final ReviewRepository reviews;
	private final UserService users;
	private final Reminders reminders;

	public ReviewInvitations(ReservationService reservations, OrderService orders, ReviewRepository reviews,
			UserService users, Reminders reminders) {
		this.reservations = reservations;
		this.orders = orders;
		this.reviews = reviews;
		this.users = users;
		this.reminders = reminders;
	}

	/** @return how many clients were invited */
	public int send(Instant now) {
		Instant from = now.minus(NOT_OLDER_THAN);
		Instant to = now.minus(AFTER);
		List<ReviewEvents.InvitationDue> due = new ArrayList<>();
		reservations.completedBetween(from, to)
			.forEach(r -> due.add(new ReviewEvents.InvitationDue(r.getClientId(), r.getClientUserId(), r.getProviderType(),
					r.getProviderId(), r.getProviderUserId(), false, r.getId(), r.getSnapshot().title())));
		orders.deliveredBetween(from, to)
			.forEach(o -> due.add(new ReviewEvents.InvitationDue(o.getClientId(), o.getClientUserId(), ProviderType.ARTISAN,
					o.getArtisanId(), o.getArtisanUserId(), true, o.getId(), o.getReference())));
		return reminders.send(due, now, i -> "review:" + i.clientId() + ":" + i.targetType() + ":" + i.targetId(),
				i -> canReview(i) && canBeAsked(i) ? Optional.of(i) : Optional.empty());
	}

	/** Without this, the one invitation would be used up by a mail that is never written. */
	private boolean canBeAsked(ReviewEvents.InvitationDue i) {
		return users.findById(i.clientUserId()).filter(u -> u.isEnabled() && u.receives(EmailTopic.REVIEWS)).isPresent();
	}

	private boolean canReview(ReviewEvents.InvitationDue i) {
		return reviews.findByClientIdAndTargetTypeAndTargetId(i.clientId(), i.targetType(), i.targetId()).isEmpty()
				&& users.findById(i.targetUserId()).filter(u -> u.getStatus() != UserStatus.CLOSED).isPresent();
	}
}
