package ma.marocsphere.modules.payouts.models;

/**
 * A payout (3.12): {@code PENDING} once created (the transfer is to be made), then {@code PAID}
 * with the bank's reference, or {@code FAILED} (its earnings go back to the next payout).
 */
public enum PayoutStatus {
	PENDING, PAID, FAILED
}
