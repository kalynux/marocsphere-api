package ma.marocsphere.modules.bookings.services;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import ma.marocsphere.modules.bookings.models.AvailabilityRule;
import ma.marocsphere.modules.bookings.models.OfferingType;
import ma.marocsphere.modules.bookings.models.WeeklyWindow;

/**
 * Turns an availability rule into what a client can book (ADR-002 D-2). Pure: no database, no
 * clock; the caller passes "now" and the provider's busy times.
 *
 * <ul>
 *   <li><b>Fixed slots</b> (workshops, experiences): each window is cut into consecutive sessions
 *       of the offering's duration from its start; what is left at the end is unused. A slot is
 *       full when its seats are taken, and closed (0 seats) when the provider is busy then with
 *       anything else: another slot start, another offering (D-54).</li>
 *   <li><b>Ranges</b> (private tours): each window minus the provider's busy times, starting on
 *       the hour or half hour, kept when at least {@code minHours} long.</li>
 *   <li>Bookable from {@code max(minNoticeHours, 3)} hours ahead (the provider needs 2 h to
 *       accept, D-3) up to {@value #HORIZON_DAYS} days ahead.</li>
 * </ul>
 */
public final class SlotCalculator {

	public static final ZoneId ZONE = ZoneId.of("Africa/Casablanca");

	public static final int HORIZON_DAYS = 90;

	/** Under this notice the provider could not accept in time (confirmBy is 2 h before the start). */
	public static final int NOTICE_FLOOR_HOURS = 3;

	private SlotCalculator() {
	}

	public record Interval(Instant start, Instant end) {

		boolean overlaps(Instant otherStart, Instant otherEnd) {
			return start.isBefore(otherEnd) && otherStart.isBefore(end);
		}
	}

	/** An active booking of the provider: it holds their time. */
	public record Busy(OfferingType offeringType, String offeringId, Instant start, Instant end, int participants) {
	}

	public record Slot(Instant startAt, Instant endAt, int capacity, int seatsLeft) {
	}

	public record Range(Instant startAt, Instant endAt) {
	}

	public static Instant earliestStart(Instant now, int minNoticeHours) {
		return now.plus(Duration.ofHours(Math.max(minNoticeHours, NOTICE_FLOOR_HOURS)));
	}

	public static Instant latestStart(Instant now) {
		return now.plus(Duration.ofDays(HORIZON_DAYS));
	}

	/** The rule's windows on one local date, as instants; none on a blocked date. */
	public static List<Interval> windowsOn(AvailabilityRule rule, LocalDate date) {
		if (rule.getBlockedDates().contains(date.toString())) {
			return List.of();
		}
		return rule.getWeekly().stream()
			.filter(w -> w.isOn(date.getDayOfWeek()))
			.sorted(Comparator.comparing(WeeklyWindow::start))
			.map(w -> new Interval(ZonedDateTime.of(date, w.startTime(), ZONE).toInstant(),
					ZonedDateTime.of(date, w.endTime(), ZONE).toInstant()))
			.filter(i -> i.start().isBefore(i.end()))
			.toList();
	}

	/** Every session of {@code minutes} on one date, before notice and busy times. */
	public static List<Interval> sessionsOn(AvailabilityRule rule, LocalDate date, int minutes) {
		List<Interval> sessions = new ArrayList<>();
		for (Interval window : windowsOn(rule, date)) {
			for (Instant t = window.start(); !t.plus(Duration.ofMinutes(minutes)).isAfter(window.end());
					t = t.plus(Duration.ofMinutes(minutes))) {
				sessions.add(new Interval(t, t.plus(Duration.ofMinutes(minutes))));
			}
		}
		return sessions;
	}

	/** The fixed slots from {@code from} to {@code to} (local dates, both included). */
	public static List<Slot> slots(AvailabilityRule rule, Offering offering, LocalDate from, LocalDate to, Instant now,
			List<Busy> busy) {
		Instant earliest = earliestStart(now, offering.minNoticeHours());
		Instant latest = latestStart(now);
		List<Slot> slots = new ArrayList<>();
		for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
			for (Interval s : sessionsOn(rule, date, offering.durationMinutes())) {
				if (s.start().isBefore(earliest) || s.start().isAfter(latest)) {
					continue;
				}
				slots.add(new Slot(s.start(), s.end(), offering.capacity(), seatsLeft(offering, s, busy)));
			}
		}
		return slots;
	}

	/**
	 * Seats left in a slot: none when the provider is busy then with anything but this same slot;
	 * otherwise the capacity minus the seats already booked in it.
	 */
	public static int seatsLeft(Offering offering, Interval slot, List<Busy> busy) {
		int taken = 0;
		for (Busy b : busy) {
			if (!slot.overlaps(b.start(), b.end())) {
				continue;
			}
			boolean sameSlot = b.offeringType() == offering.type() && b.offeringId().equals(offering.id())
					&& b.start().equals(slot.start());
			if (!sameSlot) {
				return 0;
			}
			taken += b.participants();
		}
		return Math.max(0, offering.capacity() - taken);
	}

	/** A private tour's free ranges from {@code from} to {@code to}. */
	public static List<Range> ranges(AvailabilityRule rule, Offering offering, LocalDate from, LocalDate to,
			Instant now, List<Busy> busy) {
		Instant earliest = earliestStart(now, offering.minNoticeHours());
		Instant latest = latestStart(now);
		long shortest = offering.minHours() * 60L;
		List<Busy> sorted = busy.stream().sorted(Comparator.comparing(Busy::start)).toList();
		List<Range> ranges = new ArrayList<>();
		for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
			for (Interval window : windowsOn(rule, date)) {
				for (Interval free : subtract(window, sorted)) {
					Instant start = roundUpToHalfHour(free.start().isBefore(earliest) ? earliest : free.start());
					if (start.isAfter(latest) || Duration.between(start, free.end()).toMinutes() < shortest) {
						continue;
					}
					ranges.add(new Range(start, free.end()));
				}
			}
		}
		return ranges;
	}

	/** Can a private tour run from {@code start} to {@code end}? Busy times are checked by the caller. */
	public static boolean isOpenForHours(AvailabilityRule rule, Offering offering, Instant start, Instant end,
			Instant now) {
		if (!isOnHalfHour(start) || start.isBefore(earliestStart(now, offering.minNoticeHours()))
				|| start.isAfter(latestStart(now))) {
			return false;
		}
		LocalDate date = start.atZone(ZONE).toLocalDate();
		return windowsOn(rule, date).stream().anyMatch(w -> !w.start().isAfter(start) && !end.isAfter(w.end()));
	}

	/** Is {@code start} one of the offering's slots? Seats are checked by the caller. */
	public static boolean isSlotStart(AvailabilityRule rule, Offering offering, Instant start, Instant now) {
		if (start.isBefore(earliestStart(now, offering.minNoticeHours())) || start.isAfter(latestStart(now))) {
			return false;
		}
		LocalDate date = start.atZone(ZONE).toLocalDate();
		return sessionsOn(rule, date, offering.durationMinutes()).stream().anyMatch(s -> s.start().equals(start));
	}

	static boolean isOnHalfHour(Instant instant) {
		ZonedDateTime local = instant.atZone(ZONE);
		return local.getMinute() % 30 == 0 && local.getSecond() == 0 && local.getNano() == 0;
	}

	static Instant roundUpToHalfHour(Instant instant) {
		ZonedDateTime hour = instant.atZone(ZONE).truncatedTo(ChronoUnit.HOURS);
		for (int minutes = 0; ; minutes += 30) {
			Instant candidate = hour.plusMinutes(minutes).toInstant();
			if (!candidate.isBefore(instant)) {
				return candidate;
			}
		}
	}

	/** {@code window} without the busy intervals ({@code busy} sorted by start). */
	static List<Interval> subtract(Interval window, List<Busy> busy) {
		List<Interval> free = new ArrayList<>();
		Instant cursor = window.start();
		for (Busy b : busy) {
			if (!window.overlaps(b.start(), b.end())) {
				continue;
			}
			if (b.start().isAfter(cursor)) {
				free.add(new Interval(cursor, b.start()));
			}
			if (b.end().isAfter(cursor)) {
				cursor = b.end();
			}
		}
		if (cursor.isBefore(window.end())) {
			free.add(new Interval(cursor, window.end()));
		}
		return free;
	}
}
