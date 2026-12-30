package ma.marocsphere.modules.trips.events;

import java.util.List;

import ma.marocsphere.modules.trips.models.TripGroup;
import ma.marocsphere.modules.trips.models.TripMemberStatus;

public final class TripEvents {

	private TripEvents() {
	}

	/** Someone asked to join: the organiser answers. */
	public record Requested(TripGroup trip) {
	}

	/** {@code status}: MEMBER (accepted), DECLINED, INVITED or REMOVED, always by someone else than this person. */
	public record Answered(TripGroup trip, String userId, TripMemberStatus status) {
	}

	/** {@code firstUnreadUserIds}: the members who had read everything before it. */
	public record MessageSent(TripGroup trip, String senderUserId, List<String> firstUnreadUserIds) {
	}

	/** Staff hid the group, changed the reason, or showed it again. */
	public record Moderated(TripGroup trip) {
	}
}
