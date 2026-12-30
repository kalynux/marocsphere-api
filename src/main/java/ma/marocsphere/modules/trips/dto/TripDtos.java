package ma.marocsphere.modules.trips.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ma.marocsphere.modules.itineraries.models.StopKind;
import ma.marocsphere.modules.trips.models.TripMemberStatus;
import ma.marocsphere.modules.trips.models.TripStatus;
import ma.marocsphere.modules.users.dto.AccountFields;

/** The travel groups (D-212). Nobody's account id, email or phone is ever given to another traveller. */
public final class TripDtos {

	/** The organiser included. */
	public static final int MAX_PLACES = 12;

	private static final String ADULT = "Travel groups are for people of 18 or older";

	private TripDtos() {
	}

	// ── Requests ─────────────────────────────────────────────────────────────

	/** {@code interestGroupId}: one of the community's groups, or null. */
	public record TripRequest(
			@NotBlank(message = "title is required") @Size(max = 80, message = "title has at most 80 characters") String title,
			@Size(max = 1000, message = "description has at most 1000 characters") String description,
			@NotBlank(message = "city is required") @Size(max = 80, message = "city has at most 80 characters") String city,
			@NotNull(message = "startDate is required") LocalDate startDate,
			@NotNull(message = "endDate is required") LocalDate endDate,
			@NotNull(message = "places is required") @Min(value = 2, message = "places is 2 to 12")
			@Max(value = MAX_PLACES, message = "places is 2 to 12") Integer places,
			@Size(max = 5, message = "At most 5 languages")
			List<@NotNull(message = "A language cannot be null") @Pattern(regexp = AccountFields.LANGUAGE, message = "Language must be a tag like fr, en or ar") String> languages,
			String interestGroupId,
			@NotNull(message = ADULT) @AssertTrue(message = ADULT) Boolean adult) {
	}

	public record JoinRequest(
			@Size(max = 500, message = "note has at most 500 characters") String note,
			@NotNull(message = ADULT) @AssertTrue(message = ADULT) Boolean adult) {
	}

	public record MessageRequest(
			@NotBlank(message = "body is required") @Size(max = 2000, message = "body has at most 2000 characters") String body) {
	}

	/** {@code day} from 1, null for the whole trip. {@code title}: a {@code NOTE}'s text, else ignored. */
	public record ProposalRequest(
			@Min(value = 1, message = "day starts at 1") Integer day,
			@NotNull(message = "kind is required") StopKind kind,
			String refId,
			@Size(max = 150, message = "title has at most 150 characters") String title,
			@Size(max = 500, message = "note has at most 500 characters") String note) {
	}

	public record KeepRequest(@NotNull(message = "kept is required") Boolean kept) {
	}

	public record ReasonRequest(
			@NotBlank(message = "Say why: the organiser reads it")
			@Size(max = 500, message = "reason has at most 500 characters") String reason) {
	}

	public record InviteRequest(
			@NotBlank(message = "email is required") @Email(message = "email is not an address") String email) {
	}

	// ── Views ────────────────────────────────────────────────────────────────

	/**
	 * One group in a list. {@code organiser}: "Amina B.", null for a visitor. {@code mine}: where the reader stands,
	 * null when they never asked. {@code unread}: a member's. {@code changeToAccept}: the city or the dates changed, and
	 * the reader has not said that they still come.
	 */
	public record TripView(String id, String title, String description, String city, LocalDate startDate,
			LocalDate endDate, int places, int memberCount, List<String> languages, String interestGroupId,
			TripStatus status, boolean past, String organiser, TripMemberStatus mine, boolean organisedByMe, int unread,
			boolean changeToAccept,			String hiddenReason, Instant createdAt) {
	}

	/** {@code id} stands for the person in this group. {@code note}: for the organiser, on a request. {@code changeToAccept}: see {@link TripView}. */
	public record MemberView(String id, String name, boolean organiser, boolean me, TripMemberStatus status, String note,
			boolean changeToAccept, Instant since) {
	}

	/** {@code body} is null when MarocSphere hid the message. {@code name} is null once the account is closed. */
	public record MessageView(String id, String memberId, String name, boolean mine, String body, boolean hidden,
			Instant createdAt) {
	}

	/** {@code available} false: the place, the artisan or the guide left the site. */
	public record ProposalView(String id, Integer day, StopKind kind, String refId, String title, String note,
			boolean available, Double latitude, Double longitude, String proposedBy, boolean mine, int votes, boolean voted,
			boolean kept) {
	}

	/** The itinerary written in the reader's own trips. */
	public record Copied(String itineraryId) {
	}

	// ── Staff ────────────────────────────────────────────────────────────────

	public record StaffPerson(String userId, String clientId, String name, String email, boolean enabled) {
	}

	/** {@code requests}: those the organiser has not answered. {@code messages}: how many, never what they say. */
	public record StaffTrip(String id, String title, String description, String city, LocalDate startDate,
			LocalDate endDate, int places, int memberCount, List<String> languages, TripStatus status, boolean onSite,
			StaffPerson organiser, long requests, Instant hiddenAt, String hiddenReason, String hiddenBy,
			Instant createdAt) {
	}

	public record StaffMember(String id, StaffPerson person, boolean organiser, TripMemberStatus status, Instant since) {
	}

	/** {@code waiting}: open groups with a request of more than two days. {@code alone}: nobody but the organiser. */
	public record StaffSummary(long open, long travellers, long waiting, long alone, long hidden) {
	}
}
