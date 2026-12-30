package ma.marocsphere.modules.network.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.marocsphere.modules.departures.dto.DepartureDtos;
import ma.marocsphere.modules.departures.models.SeatReview;
import ma.marocsphere.modules.departures.models.SeatStatus;
import ma.marocsphere.modules.network.models.DepartureReceipt;
import ma.marocsphere.modules.network.models.Partner;
import ma.marocsphere.modules.network.models.PartnerApplication;
import ma.marocsphere.modules.network.models.PartnerKind;
import ma.marocsphere.modules.network.models.PriceShare;

/** The partners around a departure, their private page and what staff keep (D-216). Amounts: MAD minor units. */
public final class NetworkDtos {

	private NetworkDtos() {
	}

	// ── Requests of staff ────────────────────────────────────────────────────

	/** {@code licence…}: an agency's. {@code trainedOn}: an animator's. A PUT replaces every field. */
	public record PartnerRequest(
			@NotBlank(message = "name is required") @Size(max = 80, message = "name has at most 80 characters") String name,
			@NotBlank(message = "city is required") @Size(max = 80, message = "city has at most 80 characters") String city,
			@Size(max = 120, message = "contact has at most 120 characters") String contact,
			@Size(max = 60, message = "licenceNumber has at most 60 characters") String licenceNumber,
			LocalDate licenceVerifiedOn, LocalDate trainedOn) {
	}

	/** {@code cooperativeId}: the page of a {@code COOPERATIVE}, for this kind alone. */
	public record NewPartner(@NotNull(message = "kind is required") PartnerKind kind,
			@NotNull(message = "partner is required") @Valid PartnerRequest partner, String cooperativeId) {
	}

	/** {@code cooperativeId}: for a {@code COOPERATIVE}, its page. */
	public record AcceptRequest(String cooperativeId) {
	}

	public record ShareRequest(@NotNull(message = "role is required") PriceShare.Role role,
			@NotNull(message = "amount is required") @Min(value = 0, message = "amount is 0 or more")
			@Max(value = 10_000_000, message = "amount is too high") Long amount,
			@NotNull(message = "per is required") PriceShare.Per per, boolean shown) {
	}

	/** Another agency, or other amounts, and the agency has to agree again. */
	public record DealRequest(String agencyId, String animatorId,
			@NotNull(message = "shares is required") @Size(max = 6, message = "6 shares at most")
			List<@NotNull(message = "A share is empty") @Valid ShareRequest> shares) {
	}

	public record TextRequest(@NotBlank(message = "Write a few words")
			@Size(max = 1000, message = "At most 1000 characters") String text) {
	}

	// ── Requests of partners ─────────────────────────────────────────────────

	/** Anybody asks to work with MarocSphere. {@code contact}: how staff answer them. */
	public record ApplicationRequest(@NotNull(message = "kind is required") PartnerKind kind,
			@NotBlank(message = "name is required") @Size(max = 80, message = "name has at most 80 characters") String name,
			@NotBlank(message = "city is required") @Size(max = 80, message = "city has at most 80 characters") String city,
			@NotBlank(message = "contact is required") @Size(max = 120, message = "contact has at most 120 characters") String contact,
			@Size(max = 60, message = "licenceNumber has at most 60 characters") String licenceNumber,
			@Size(max = 1000, message = "message has at most 1000 characters") String message) {
	}

	public record PeopleRequest(@NotNull(message = "people is required") @Min(value = 0, message = "people is 0 or more")
			@Max(value = DepartureDtos.MAX_SEATS, message = "people is 8 at most") Integer people) {
	}

	/** Null: not paid after all. */
	public record PaidRequest(LocalDate paidOn) {
	}

	// ── Views ────────────────────────────────────────────────────────────────

	/** What anybody reads of a code: who proposes the departure. */
	public record Proposer(String code, String name, PartnerKind kind) {
	}

	/** {@code cancelledAt}: it does not count any more. */
	public record ReceiptView(String id, String number, String title, String agencyName, String licenceNumber, int people,
			long pricePerPerson, long total, String currency, List<DepartureReceipt.Line> lines, Instant issuedAt,
			Instant cancelledAt, String cancelReason) {

		public static ReceiptView of(DepartureReceipt r) {
			return new ReceiptView(r.getId(), r.getNumber(), r.getTitle(), r.getAgencyName(), r.getLicenceNumber(),
					r.getPeople(), r.getPricePerPerson(), r.getTotal(), r.getCurrency(), r.getLines(), r.getIssuedAt(),
					r.getCancelledAt(), r.getCancelReason());
		}
	}

	/** {@code people}: joined with their code, or in their departures. {@code present}: those who came. */
	public record Me(String name, String city, PartnerKind kind, String code, String licenceNumber,
			String cooperativeId, int departures, int people, int present) {
	}

	/** {@code name}: null when they did not agree that this partner reads it. {@code present}: null while nobody said. */
	public record SpaceTraveller(String seatId, String name, int people, SeatStatus status, Integer present,
			ReceiptView receipt) {
	}

	/**
	 * {@code people}: of the travellers listed who are in it. {@code shares}: an agency reads all of them, the others their
	 * own. {@code accepted}: the agency sells it at today's price.
	 */
	public record SpaceDeparture(DepartureDtos.DepartureView departure, boolean accepted, int people,
			List<SpaceTraveller> travellers, List<PriceShare> shares, List<ReceiptView> cancelledReceipts,
			List<SpaceReview> reviews) {
	}

	public record SpaceReview(int rating, String text) {
	}

	// ── Staff ────────────────────────────────────────────────────────────────

	/** {@code hasLink}: a private link was made. The link itself is only ever read when it is made. */
	public record StaffPartner(String id, PartnerKind kind, String code, String name, String city, String contact,
			String licenceNumber, LocalDate licenceVerifiedOn, LocalDate trainedOn, String cooperativeId, boolean hasLink, Instant linkMadeAt,
			Instant suspendedAt, String suspendedReason, Instant createdAt) {

		public static StaffPartner of(Partner p) {
			return new StaffPartner(p.getId(), p.getKind(), p.getCode(), p.getName(), p.getCity(), p.getContact(),
					p.getLicenceNumber(), p.getLicenceVerifiedOn(), p.getTrainedOn(), p.getCooperativeId(), p.getKeyAt() != null, p.getKeyAt(),
					p.getSuspendedAt(), p.getSuspendedReason(), p.getCreatedAt());
		}
	}

	/** Waits for staff. */
	public record StaffApplication(String id, PartnerKind kind, String name, String city, String contact, String licenceNumber,
			String message, Instant createdAt) {

		public static StaffApplication of(PartnerApplication a) {
			return new StaffApplication(a.getId(), a.getKind(), a.getName(), a.getCity(), a.getContact(), a.getLicenceNumber(),
					a.getMessage(), a.getCreatedAt());
		}
	}

	/** Shown once: the database holds its hash only. */
	public record PartnerKey(String key) {
	}

	/** With {@code people} travellers: what comes in, what is paid out, what is left (below 0: the price is too low). */
	public record Balance(int people, long income, long paidOut, long left) {
	}

	public record StaffSeatInfo(String seatId, String proposerName, Integer present, SeatReview review) {
	}

	public record StaffDeal(StaffPartner agency, StaffPartner animator, boolean accepted, Instant acceptedAt,
			List<PriceShare> shares, Balance atMinimum, Balance atMaximum, boolean commissionsAllowed,
			List<StaffSeatInfo> seats, List<ReceiptView> receipts) {
	}

	/** {@code closedAt} null: staff have to look. */
	public record StaffReport(String id, String partnerId, String partnerName, PartnerKind partnerKind, String departureId,
			String departureTitle, LocalDate departureDate, boolean departurePaused, String text, Instant createdAt,
			Instant closedAt, String answer) {
	}

	public record PartnerResult(String id, String name, PartnerKind kind, int departures, int people, int present) {
	}

	/**
	 * What happened between two days. {@code sharesToPay}: of the departures that left with an agency.
	 * {@code priceDifferences}: travellers who did not pay the price of the page. {@code averageRating}: null without a review.
	 */
	public record Results(int departures, int guaranteed, int cancelled, int people, int present, int sharesToPay,
			int sharesPaid, int receipts, long received, int reviews, Double averageRating, int priceDifferences,
			long openReports, long passports, List<PartnerResult> partners) {
	}
}
