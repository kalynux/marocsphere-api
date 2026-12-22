package ma.marocsphere.modules.bookings.services;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.bookings.dto.BookingDtos;
import ma.marocsphere.modules.bookings.models.AvailabilityRule;
import ma.marocsphere.modules.bookings.models.OfferingType;
import ma.marocsphere.modules.bookings.models.WeeklyWindow;
import ma.marocsphere.modules.bookings.repositories.AvailabilityRuleRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;

/**
 * The weekly availability of each offering (ADR-002 D-2), set by its provider. Replaced whole on
 * each save: the dashboards edit the week as one form.
 */
@Service
public class AvailabilityService {

	private final AvailabilityRuleRepository rules;
	private final Clock clock;

	public AvailabilityService(AvailabilityRuleRepository rules, Clock clock) {
		this.rules = rules;
		this.clock = clock;
	}

	public Optional<AvailabilityRule> find(OfferingType type, String offeringId) {
		return rules.findByOfferingTypeAndOfferingId(type, offeringId);
	}

	public BookingDtos.AvailabilityView view(Offering offering) {
		return find(offering.type(), offering.id()).map(AvailabilityService::view)
			.orElseGet(() -> new BookingDtos.AvailabilityView(offering.type(), offering.id(), SlotCalculator.ZONE.getId(),
					List.of(), List.of(), null));
	}

	/**
	 * Each window must end after it starts, fit one session (the duration, or a private tour's
	 * minimum hours, when already set) and not overlap another window of the same day. Blocked
	 * dates in the past are dropped.
	 */
	public BookingDtos.AvailabilityView replace(Offering offering, BookingDtos.AvailabilityRequest req) {
		List<WeeklyWindow> weekly = validWindows(offering, req.weekly());
		LocalDate today = LocalDate.now(clock.withZone(SlotCalculator.ZONE));
		List<String> blocked = req.blockedDates() == null ? List.of()
				: req.blockedDates().stream().filter(d -> !d.isBefore(today)).distinct().sorted()
					.map(LocalDate::toString).toList();
		AvailabilityRule rule = find(offering.type(), offering.id())
			.orElseGet(() -> new AvailabilityRule(offering.type(), offering.id(), offering.providerType(),
					offering.providerId(), SlotCalculator.ZONE.getId()));
		rule.setWeekly(weekly);
		rule.setBlockedDates(blocked);
		try {
			return view(rules.save(rule));
		}
		catch (OptimisticLockingFailureException | DuplicateKeyException ex) {
			throw new AppException(ErrorCode.CONFLICT, "The availability changed meanwhile: reload it and try again");
		}
	}

	private static List<WeeklyWindow> validWindows(Offering offering, List<BookingDtos.Window> windows) {
		Map<String, String> problems = new LinkedHashMap<>();
		List<Indexed> list = new ArrayList<>();
		Integer shortest = offering.shortestSessionMinutes();
		for (int i = 0; i < windows.size(); i++) {
			BookingDtos.Window w = windows.get(i);
			WeeklyWindow window = new WeeklyWindow(w.dayOfWeek(), w.start(), w.end());
			if (window.minutes() <= 0) {
				problems.put("weekly[" + i + "].end", "The window must end after it starts");
				continue;
			}
			if (shortest != null && window.minutes() < shortest) {
				problems.put("weekly[" + i + "].end", "The window is shorter than one session (" + shortest + " min)");
			}
			list.add(new Indexed(i, window));
		}
		list.sort(Comparator.comparing((Indexed x) -> x.window().dayOfWeek()).thenComparing(x -> x.window().start()));
		for (int k = 1; k < list.size(); k++) {
			WeeklyWindow before = list.get(k - 1).window();
			WeeklyWindow after = list.get(k).window();
			if (before.dayOfWeek() == after.dayOfWeek() && after.start().compareTo(before.end()) < 0) {
				problems.put("weekly[" + list.get(k).index() + "]", "Overlaps another window of the same day");
			}
		}
		if (!problems.isEmpty()) {
			throw new AppException(ErrorCode.VALIDATION_ERROR, "Validation failed", Map.of("fields", problems));
		}
		return list.stream().map(Indexed::window).toList();
	}

	private record Indexed(int index, WeeklyWindow window) {
	}

	private static BookingDtos.AvailabilityView view(AvailabilityRule r) {
		return new BookingDtos.AvailabilityView(r.getOfferingType(), r.getOfferingId(), r.getTimezone(), r.getWeekly(),
				r.getBlockedDates(), r.getUpdatedAt());
	}
}
