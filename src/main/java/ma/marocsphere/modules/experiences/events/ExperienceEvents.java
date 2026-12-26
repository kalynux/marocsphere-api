package ma.marocsphere.modules.experiences.events;

import ma.marocsphere.modules.experiences.models.Experience;

/** What happened to an experience, for the modules that care (notifications). */
public final class ExperienceEvents {

	private ExperienceEvents() {
	}

	/** Staff hid it, changed the reason, or show it again ({@code experience.isHidden()}), P1.9. */
	public record Moderated(Experience experience) {
	}
}
