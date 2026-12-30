package ma.marocsphere.modules.departures.models;

import java.time.Instant;

/**
 * What a traveller says of the outing (D-216). {@code priceAsShown}: they paid the price of the page.
 * {@code forProposer}: who sent them may read it.
 */
public record SeatReview(int rating, String text, boolean priceAsShown, boolean forProposer, Instant at) {
}
