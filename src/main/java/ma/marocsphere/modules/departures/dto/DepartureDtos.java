package ma.marocsphere.modules.departures.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ma.marocsphere.modules.departures.models.CancelCause;
import ma.marocsphere.modules.departures.models.DepartureStatus;
import ma.marocsphere.modules.departures.models.HostType;
import ma.marocsphere.modules.departures.models.ProgrammeStep;
import ma.marocsphere.modules.departures.models.SeatReview;
import ma.marocsphere.modules.departures.models.SeatStatus;
import ma.marocsphere.modules.users.dto.AccountFields;

/** The departures (D-213). A traveller never reads who else comes, only how many. */
public final class DepartureDtos {

	public static final int MAX_PEOPLE = 30;

	/** An outing or a workshop, not a tour: neither the transport nor the nights are part of it. */
	public static final int MAX_DAYS = 3;

	/** For one traveller, themselves included. */
	public static final int MAX_SEATS = 8;

	private static final String ADULT = "Joining is for people of 18 or older";

	private DepartureDtos() {
	}

	// ── Requests ─────────────────────────────────────────────────────────────

	public record StepRequest(
			@NotNull(message = "day is required") @Min(value = 1, message = "day starts at 1") Integer day,
			@NotBlank(message = "title is required") @Size(max = 120, message = "title has at most 120 characters") String title,
			@Size(max = 500, message = "details has at most 500 characters") String details) {
	}

	/** A PUT replaces every field. */
	public record DepartureRequest(
			@NotBlank(message = "title is required") @Size(max = 80, message = "title has at most 80 characters") String title,
			@NotBlank(message = "description is required") @Size(max = 2000, message = "description has at most 2000 characters") String description,
			@NotBlank(message = "city is required") @Size(max = 80, message = "city has at most 80 characters") String city,
			@NotBlank(message = "meetingPoint is required") @Size(max = 200, message = "meetingPoint has at most 200 characters") String meetingPoint,
			@NotNull(message = "startDate is required") LocalDate startDate,
			@NotNull(message = "startTime is required") @Pattern(regexp = "([01][0-9]|2[0-3]):[0-5][0-9]", message = "startTime is like 09:00") String startTime,
			@NotNull(message = "endDate is required") LocalDate endDate,
			@NotNull(message = "decideBy is required") LocalDate decideBy,
			@NotNull(message = "minPeople is required") @Min(value = 1, message = "minPeople is 1 to 30")
			@Max(value = MAX_PEOPLE, message = "minPeople is 1 to 30") Integer minPeople,
			@NotNull(message = "maxPeople is required") @Min(value = 1, message = "maxPeople is 1 to 30")
			@Max(value = MAX_PEOPLE, message = "maxPeople is 1 to 30") Integer maxPeople,
			@NotNull(message = "pricePerPerson is required") @Min(value = 100, message = "Price per person is at least 100 (1.00 MAD)")
			@Max(value = 10_000_000, message = "Price per person is too high") Long pricePerPerson,
			@NotNull(message = "Say what the price pays") @Size(min = 1, max = 12, message = "included has 1 to 12 lines")
			List<@NotBlank(message = "A line is empty") @Size(max = 120, message = "A line has at most 120 characters") String> included,
			@NotNull(message = "programme is required") @Size(min = 1, max = 40, message = "programme has 1 to 40 steps")
			List<@NotNull(message = "A step is empty") @Valid StepRequest> programme,
			@NotNull(message = "languages is required") @Size(min = 1, max = 5, message = "1 to 5 languages")
			List<@NotNull(message = "A language cannot be null") @Pattern(regexp = AccountFields.LANGUAGE, message = "Language must be a tag like fr, en or ar") String> languages) {
	}

	/** Staff, for a cooperative with a page on the site. {@code artisanId}: its member who receives the travellers. */
	public record StaffRequest(@NotBlank(message = "cooperativeId is required") String cooperativeId,
			@NotBlank(message = "Say which artisan receives the travellers") String artisanId,
			@NotNull(message = "departure is required") @Valid DepartureRequest departure) {
	}

	/** {@code waitlist}: on the waiting list when there is not enough room, instead of a refusal. {@code via}: the code of who proposed it; one we do not know is ignored. {@code shareName}: they
	 * may read the first name. */
	public record JoinRequest(
			@NotNull(message = "people is required") @Min(value = 1, message = "people is 1 to 8")
			@Max(value = MAX_SEATS, message = "people is 1 to 8") Integer people,
			@Size(max = 500, message = "note has at most 500 characters") String note,
			@NotNull(message = ADULT) @AssertTrue(message = ADULT) Boolean adult, Boolean waitlist,
			@Size(max = 40, message = "via has at most 40 characters") String via, Boolean shareName) {
	}

	/** After the outing. {@code forProposer}: who sent them may read it. */
	public record ReviewRequest(
			@NotNull(message = "rating is required") @Min(value = 1, message = "rating is 1 to 5")
			@Max(value = 5, message = "rating is 1 to 5") Integer rating,
			@Size(max = 1000, message = "text has at most 1000 characters") String text,
			@NotNull(message = "Say whether you paid the price of the page") Boolean priceAsShown, Boolean forProposer) {
	}

	public record ReasonRequest(
			@NotBlank(message = "Say why: the travellers read it")
			@Size(max = 500, message = "reason has at most 500 characters") String reason) {
	}

	// ── Views ────────────────────────────────────────────────────────────────

	/** {@code id}: the guide's or the cooperative's page. {@code onSite} false: that page cannot be opened. */
	public record Host(HostType type, String id, String name, String city, boolean onSite) {
	}

	/** The member of a cooperative who receives the travellers. */
	public record Artisan(String id, String name) {
	}

	/**
	 * {@code people}: with the traveller themselves. {@code askedToConfirm}: it leaves in three days or less, and they
	 * have not said yet that they still come. {@code proposedBy}: the partner whose code they came with.
	 */
	public record Mine(SeatStatus status, int people, String note, boolean askedToConfirm, String proposedBy,
			boolean reviewable, SeatReview review, boolean hasReceipt) {
	}

	/** The licensed agency that sells it and is paid on the day (D-216). */
	public record Seller(String name, String licenceNumber, LocalDate licenceVerifiedOn) {
	}

	/**
	 * {@code joinable}: places are left and it is still time. {@code waitable}: it is still time, places or not. {@code mine}: the reader's own places, null when they never
	 * joined. {@code artisan}: null for a guide's.
	 */
	public record DepartureView(String id, Host host, Artisan artisan, DepartureStatus status, String title, String description,
			String city, String meetingPoint, LocalDate startDate, String startTime, LocalDate endDate, LocalDate decideBy,
			int minPeople, int maxPeople, int peopleCount, long pricePerPerson, String currency, List<String> included,
			List<ProgrammeStep> programme, List<String> languages, boolean joinable, boolean waitable, boolean past, Mine mine,
			CancelCause cancelCause, String cancelReason, Instant createdAt, Seller seller, boolean paused) {
	}

	/** For the host and staff. {@code name}: null once the account is closed. {@code comingAt}: they said they still come. */
	public record SeatView(String id, String name, int people, String note, SeatStatus status, Instant since,
			Instant comingAt) {
	}

	// ── Staff ────────────────────────────────────────────────────────────────

	/** {@code onSite}: visitors find it. */
	public record StaffDeparture(DepartureView departure, boolean onSite) {
	}

	public record StaffSeat(SeatView seat, String userId, String email) {
	}

	/** {@code proposed} wait for staff. {@code deciding}: too few people and a week or less to find them. */
	public record StaffSummary(long proposed, long open, long confirmed, long travellers, long deciding, long cancelled) {
	}
}
