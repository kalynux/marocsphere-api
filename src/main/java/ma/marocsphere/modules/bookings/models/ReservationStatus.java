package ma.marocsphere.modules.bookings.models;

import java.util.List;

/**
 * A booking's life (ADR-002 D-3):
 *
 * <pre>
 *   PENDING_PAYMENT ──paid──▶ AWAITING_CONFIRMATION ──accept──▶ CONFIRMED ──▶ COMPLETED | NO_SHOW
 *        │ not paid in time,       │ reject            │ provider did not
 *        │ declined                ▼                   │ answer in time
 *        ▼                     REJECTED                ▼
 *     EXPIRED ◀────────────────────────────────────── EXPIRED
 *   CANCELLED: by the client (before the start), the provider or an admin, from any active status.
 * </pre>
 */
public enum ReservationStatus {
	PENDING_PAYMENT,
	AWAITING_CONFIRMATION,
	CONFIRMED,
	COMPLETED,
	NO_SHOW,
	REJECTED,
	EXPIRED,
	CANCELLED;

	/** These hold the provider's time: nobody else can book it meanwhile. */
	public static final List<ReservationStatus> ACTIVE = List.of(PENDING_PAYMENT, AWAITING_CONFIRMATION, CONFIRMED);

	public boolean isActive() {
		return ACTIVE.contains(this);
	}
}
