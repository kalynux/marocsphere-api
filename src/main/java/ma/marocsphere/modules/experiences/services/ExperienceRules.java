package ma.marocsphere.modules.experiences.services;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.experiences.models.Experience;

/**
 * What a published experience needs (D-53): a draft may be saved half filled in, but visitors
 * book from what is published, so the place, the duration, the group size and the price must be
 * there.
 */
final class ExperienceRules {

	/** The guide has time to confirm a booking (ADR-002 D-2). */
	static final int DEFAULT_NOTICE_HOURS = 24;

	private ExperienceRules() {
	}

	/** Why the experience cannot be published; empty when it can. */
	static List<String> publishProblems(Experience e) {
		List<String> problems = new ArrayList<>();
		if (e.getCity() == null) {
			problems.add("Say in which city the experience takes place");
		}
		if (e.getMeetingPoint() == null) {
			problems.add("Say where the group meets");
		}
		if (e.getDurationMinutes() == null) {
			problems.add("Set the duration");
		}
		if (e.getMaxParticipants() == null) {
			problems.add("Set the maximum number of participants");
		}
		if (e.getPricePerPerson() == null) {
			problems.add("Set the price per person");
		}
		return problems;
	}

	static void requirePublishable(Experience e) {
		List<String> problems = publishProblems(e);
		if (!problems.isEmpty()) {
			throw new AppException(ErrorCode.EXPERIENCE_NOT_PUBLISHABLE, ErrorCode.EXPERIENCE_NOT_PUBLISHABLE.defaultMessage(),
					Map.of("problems", problems));
		}
	}

	static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}
}
