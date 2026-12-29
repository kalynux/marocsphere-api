package ma.marocsphere.modules.itineraries.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ma.marocsphere.modules.itineraries.models.StopKind;

/** What {@code /api/client/itineraries} reads and answers (3.8, inventory #36, #93, #94). */
public final class ItineraryDtos {

	private ItineraryDtos() {
	}

	public static final int MAX_DAYS = 30;

	public static final int MAX_STOPS_PER_DAY = 20;

	// ── Requests: the whole itinerary, on create and on every save ───────────

	public record Request(
			@NotBlank(message = "title is required") @Size(max = 120, message = "title is at most 120 characters") String title,
			LocalDate startDate,
			@Size(max = 2000, message = "notes is at most 2000 characters") String notes,
			@Size(max = MAX_DAYS, message = "At most 30 days") List<@NotNull(message = "A day cannot be null") @Valid DayRequest> days) {
	}

	public record DayRequest(
			@Size(max = 80, message = "city is at most 80 characters") String city,
			@Size(max = 1000, message = "note is at most 1000 characters") String note,
			@Size(max = MAX_STOPS_PER_DAY, message = "At most 20 stops a day") List<@NotNull(message = "A stop cannot be null") @Valid StopRequest> stops) {
	}

	/**
	 * {@code refId}: the landmark, experience, artisan or guide; none for a {@code NOTE}.
	 * {@code title}: a {@code NOTE}'s text; for a linked stop the API copies its target's name.
	 */
	public record StopRequest(
			@NotNull(message = "kind is required") StopKind kind,
			String refId,
			@Size(max = 150, message = "title is at most 150 characters") String title,
			@Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "time is HH:mm") String time,
			@Size(max = 1000, message = "note is at most 1000 characters") String note) {
	}

	// ── Views ────────────────────────────────────────────────────────────────

	/**
	 * {@code available}: the target is still there (a landmark) or on the marketplace; a note is
	 * always available. {@code latitude} / {@code longitude}: an available landmark's, for the map.
	 */
	public record StopView(StopKind kind, String refId, String title, String time, String note, boolean available,
			Double latitude, Double longitude) {
	}

	/** {@code number} from 1; {@code date} when the itinerary has a {@code startDate}. */
	public record DayView(int number, LocalDate date, String city, String note, List<StopView> stops) {
	}

	/** {@code shareToken}: the public link's, null while the trip is private (D-207). */
	public record ItineraryView(String id, String title, LocalDate startDate, LocalDate endDate, String notes,
			boolean generatedByAi, List<DayView> days, String shareToken, Instant createdAt, Instant updatedAt) {
	}

	/** A list entry. {@code cities}: the days' cities, in order, each once. */
	public record ItinerarySummary(String id, String title, LocalDate startDate, LocalDate endDate, int dayCount,
			int stopCount, List<String> cities, boolean generatedByAi, String shareToken, Instant createdAt,
			Instant updatedAt) {
	}

	// ── The public link (D-207) ───────────────────────────────────────────────

	public record Share(String shareToken) {
	}

	/**
	 * What anyone with the link sees: the title, the cities and the places. Never who travels, when, or a free text
	 * (the notes, the {@code NOTE} stops): they can hold a hotel, a phone number, the days a home is empty.
	 */
	public record SharedTrip(String title, List<SharedDay> days) {
	}

	public record SharedDay(int number, String city, List<SharedStop> stops) {
	}

	/** {@code latitude} / {@code longitude}: a landmark's, or the point an artisan or a guide agreed to show. */
	public record SharedStop(StopKind kind, String refId, String title, Double latitude, Double longitude) {
	}
}
