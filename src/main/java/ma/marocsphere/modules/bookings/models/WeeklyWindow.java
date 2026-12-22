package ma.marocsphere.modules.bookings.models;

import java.time.DayOfWeek;
import java.time.LocalTime;

/**
 * One opening window of a week (ADR-002 D-2), in the rule's time zone: {@code dayOfWeek} 0 is
 * Sunday … 6 is Saturday (as JavaScript's {@code getDay()}), times {@code HH:mm}.
 */
public record WeeklyWindow(int dayOfWeek, String start, String end) {

	public LocalTime startTime() {
		return LocalTime.parse(start);
	}

	public LocalTime endTime() {
		return LocalTime.parse(end);
	}

	public int minutes() {
		return (endTime().toSecondOfDay() - startTime().toSecondOfDay()) / 60;
	}

	public boolean isOn(DayOfWeek day) {
		return dayOfWeek == day.getValue() % 7;
	}
}
