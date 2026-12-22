package ma.marocsphere.modules.reviews.events;

import ma.marocsphere.modules.reviews.models.Review;

/** What the reviews module tells the rest of the app (3.6): notifications listen. */
public final class ReviewEvents {

	private ReviewEvents() {
	}

	/** A client wrote their first review of this artisan or guide (not an edit). */
	public record Received(Review review) {
	}
}
