package ma.marocsphere.modules.reviews.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import ma.marocsphere.modules.bookings.services.ReservationService;
import ma.marocsphere.modules.clients.models.Client;
import ma.marocsphere.modules.clients.services.ClientService;
import ma.marocsphere.modules.orders.services.OrderService;
import org.springframework.stereotype.Service;

/**
 * Whether the site asks a client to review MarocSphere now (P2.7, D-89): once they had a completed
 * booking or a delivered order, while they have no review, and not within {@link #AFTER_LATER} of
 * their last "later". There is no limit on how often they are asked.
 */
@Service
public class PlatformReviewPrompts {

	static final Duration AFTER_LATER = Duration.ofDays(14);

	private final ClientService clients;
	private final PlatformReviewService reviews;
	private final ReservationService reservations;
	private final OrderService orders;
	private final Clock clock;

	public PlatformReviewPrompts(ClientService clients, PlatformReviewService reviews, ReservationService reservations,
			OrderService orders, Clock clock) {
		this.clients = clients;
		this.reviews = reviews;
		this.reservations = reservations;
		this.orders = orders;
		this.clock = clock;
	}

	public boolean ask(String userId) {
		Client client = clients.requireOwn(userId);
		Instant later = client.getPlatformReviewLaterAt();
		if (later != null && clock.instant().isBefore(later.plus(AFTER_LATER))) {
			return false;
		}
		return reviews.own(userId).isEmpty()
				&& (reservations.hasCompleted(client.getId()) || orders.hasDelivered(client.getId()));
	}

	public void later(String userId) {
		clients.putOffPlatformReview(userId, clock.instant());
	}
}
