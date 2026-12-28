package ma.marocsphere.modules.reviews.events;

import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.reviews.models.Review;

/** What the reviews module tells the rest of the app (3.6): notifications listen. */
public final class ReviewEvents {

	private ReviewEvents() {
	}

	/**
	 * A client may be invited to review this artisan or guide (P2.6): a session or a delivery is a day old and
	 * they have not. {@code sourceId}: the order when {@code order}, else the booking; {@code title}: the
	 * order's reference, or what was booked.
	 */
	public record InvitationDue(String clientId, String clientUserId, ProviderType targetType, String targetId,
			String targetUserId, boolean order, String sourceId, String title) {
	}

	/** A client wrote their first review of this artisan or guide (not an edit). */
	public record Received(Review review) {
	}
}
