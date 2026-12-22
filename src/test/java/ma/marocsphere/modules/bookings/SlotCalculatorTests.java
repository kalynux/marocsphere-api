package ma.marocsphere.modules.bookings;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import ma.marocsphere.modules.bookings.models.AvailabilityRule;
import ma.marocsphere.modules.bookings.models.OfferingType;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.bookings.models.Reservation;
import ma.marocsphere.modules.bookings.models.WeeklyWindow;
import ma.marocsphere.modules.bookings.services.Offering;
import ma.marocsphere.modules.bookings.services.SlotCalculator;
import ma.marocsphere.modules.bookings.services.SlotCalculator.Busy;
import ma.marocsphere.modules.bookings.services.SlotCalculator.Range;
import ma.marocsphere.modules.bookings.services.SlotCalculator.Slot;
import org.junit.jupiter.api.Test;

/** Slots and ranges from a weekly rule (ADR-002 D-2), without a database.
 * Times are built from local times through the zone, never with a fixed offset: Morocco's offset
 * to UTC changes with the time zone data (UTC+0 from September 2026, tzdata 2026f). */
class SlotCalculatorTests {

	/** Thursday 1 July 2027, around midnight in Morocco. */
	static final Instant NOW = Instant.parse("2027-07-01T00:00:00Z");

	/** Monday. */
	static final LocalDate MONDAY = LocalDate.parse("2027-07-05");

	static AvailabilityRule rule(WeeklyWindow... windows) {
		AvailabilityRule rule = new AvailabilityRule(OfferingType.WORKSHOP, "w1", ProviderType.ARTISAN, "a1",
				"Africa/Casablanca");
		rule.setWeekly(List.of(windows));
		return rule;
	}

	static Offering workshop(int minutes, int capacity, int noticeHours) {
		return new Offering(OfferingType.WORKSHOP, "w1", ProviderType.ARTISAN, "a1", "u1", "Pottery", "Safi", 20_000L,
				"MAD", Reservation.PriceUnit.PERSON, minutes, capacity, null, null, noticeHours, null, null);
	}

	static Offering tour(int minHours) {
		return new Offering(OfferingType.GUIDE, "g1", ProviderType.GUIDE, "g1", "u2", "Private tour", "Fès", 15_000L,
				"MAD", Reservation.PriceUnit.HOUR, null, 1, minHours, 8, 24, null, null);
	}

	static Instant at(String localTime) {
		return MONDAY.atTime(java.time.LocalTime.parse(localTime)).atZone(SlotCalculator.ZONE).toInstant();
	}

	@Test
	void aWindowIsCutIntoConsecutiveSessionsAndTheRestIsUnused() {
		List<Slot> slots = SlotCalculator.slots(rule(new WeeklyWindow(1, "09:00", "13:00")), workshop(90, 6, 24), MONDAY,
				MONDAY, NOW, List.of());

		assertThat(slots).extracting(Slot::startAt).containsExactly(at("09:00"), at("10:30"));
		assertThat(slots.getFirst().endAt()).isEqualTo(at("10:30"));
		assertThat(slots).allSatisfy(s -> assertThat(s.seatsLeft()).isEqualTo(6));
	}

	@Test
	void onlyTheMatchingDaysAndNotBlockedDates() {
		AvailabilityRule rule = rule(new WeeklyWindow(1, "09:00", "11:00"), new WeeklyWindow(3, "09:00", "11:00"));
		assertThat(SlotCalculator.slots(rule, workshop(120, 4, 24), MONDAY, MONDAY.plusDays(6), NOW, List.of()))
			.extracting(s -> s.startAt().atZone(SlotCalculator.ZONE).getDayOfWeek().getValue())
			.containsExactly(1, 3);

		rule.setBlockedDates(List.of(MONDAY.toString()));
		assertThat(SlotCalculator.slots(rule, workshop(120, 4, 24), MONDAY, MONDAY.plusDays(6), NOW, List.of()))
			.hasSize(1);
	}

	@Test
	void theNoticeIsAtLeastThreeHoursAndTheHorizonNinetyDays() {
		AvailabilityRule rule = rule(new WeeklyWindow(1, "08:00", "12:00"));
		Instant now = at("05:30");
		// No notice of its own: still 3 h, so 08:00 (2 h 30 ahead) is gone, 10:00 stays.
		assertThat(SlotCalculator.slots(rule, workshop(120, 4, 0), MONDAY, MONDAY, now, List.of()))
			.extracting(Slot::startAt).containsExactly(at("10:00"));
		assertThat(SlotCalculator.slots(rule, workshop(120, 4, 24), MONDAY, MONDAY, now, List.of())).isEmpty();
		LocalDate far = MONDAY.plusWeeks(14);
		assertThat(SlotCalculator.slots(rule, workshop(120, 4, 0), far, far, now, List.of())).isEmpty();
	}

	@Test
	void seatsAreSharedInASlotAndAnyOtherBookingClosesIt() {
		Offering w = workshop(120, 6, 24);
		AvailabilityRule rule = rule(new WeeklyWindow(1, "09:00", "15:00"));
		List<Busy> busy = List.of(
				new Busy(OfferingType.WORKSHOP, "w1", at("09:00"), at("11:00"), 2),
				new Busy(OfferingType.WORKSHOP, "w1", at("09:00"), at("11:00"), 1),
				// The same provider's other workshop at 12:30 closes the 11:00 and 13:00 slots.
				new Busy(OfferingType.WORKSHOP, "w2", at("12:30"), at("13:30"), 1));

		assertThat(SlotCalculator.slots(rule, w, MONDAY, MONDAY, NOW, busy)).extracting(Slot::seatsLeft)
			.containsExactly(3, 0, 0);
	}

	@Test
	void aPrivateTourOffersWhatIsLeftOfEachWindowWhenLongEnough() {
		AvailabilityRule rule = rule(new WeeklyWindow(1, "08:00", "18:00"));
		List<Busy> busy = List.of(
				new Busy(OfferingType.EXPERIENCE, "e1", at("09:30"), at("12:30"), 4),
				new Busy(OfferingType.GUIDE, "g1", at("16:15"), at("18:00"), 1));

		List<Range> ranges = SlotCalculator.ranges(rule, tour(2), MONDAY, MONDAY, NOW, busy);

		// 08:00–09:30 is too short for 2 h; 12:30–16:15 stays.
		assertThat(ranges).containsExactly(new Range(at("12:30"), at("16:15")));
	}

	@Test
	void aRangeStartsOnTheHourOrHalfHourAfterTheNotice() {
		AvailabilityRule rule = rule(new WeeklyWindow(1, "08:00", "18:00"));
		Instant now = at("06:10").minusSeconds(24 * 3600);
		assertThat(SlotCalculator.ranges(rule, tour(2), MONDAY, MONDAY, now, List.of()))
			.containsExactly(new Range(at("08:00"), at("18:00")));

		Instant later = at("09:10").minusSeconds(24 * 3600);
		assertThat(SlotCalculator.ranges(rule, tour(2), MONDAY, MONDAY, later, List.of()))
			.containsExactly(new Range(at("09:30"), at("18:00")));
	}

	@Test
	void aPrivateTourMustStartOnTheHalfHourInsideAWindow() {
		AvailabilityRule rule = rule(new WeeklyWindow(1, "08:00", "12:00"));
		Offering tour = tour(2);
		assertThat(SlotCalculator.isOpenForHours(rule, tour, at("08:30"), at("10:30"), NOW)).isTrue();
		assertThat(SlotCalculator.isOpenForHours(rule, tour, at("08:45"), at("10:45"), NOW)).isFalse();
		assertThat(SlotCalculator.isOpenForHours(rule, tour, at("10:30"), at("12:30"), NOW)).isFalse();
		assertThat(SlotCalculator.isSlotStart(rule(new WeeklyWindow(1, "09:00", "13:00")), workshop(120, 4, 24),
				at("11:00"), NOW)).isTrue();
		assertThat(SlotCalculator.isSlotStart(rule(new WeeklyWindow(1, "09:00", "13:00")), workshop(120, 4, 24),
				at("10:00"), NOW)).isFalse();
	}
}
