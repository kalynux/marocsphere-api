package ma.marocsphere.modules.trips.events;

import java.util.List;

import ma.marocsphere.modules.trips.models.TripGroup;
import ma.marocsphere.modules.trips.models.TripMember;
import ma.marocsphere.modules.trips.models.TripMemberStatus;

/** Published inside the transaction of the change, except {@link MessageSent}. {@code trip}: after it. */
public final class TripEvents {

	private TripEvents() {
	}

	/** Someone asked to join: the organiser answers. */
	public record Requested(TripGroup trip, TripMember request) {
	}

	/** {@code status}: MEMBER (accepted), DECLINED, INVITED or REMOVED, always by someone else than this person. */
	public record Answered(TripGroup trip, String userId, TripMemberStatus status) {
	}

	/** The city or the dates are others. {@code memberUserIds}: without the organiser. */
	public record Changed(TripGroup trip, List<String> memberUserIds) {
	}

	/** The organiser ended it. {@code memberUserIds}: without them. */
	public record Closed(TripGroup trip, List<String> memberUserIds) {
	}

	public record MemberLeft(TripGroup trip) {
	}

	/** Its organiser is another member now. */
	public record Given(TripGroup trip) {
	}

	/** {@code firstUnreadUserIds}: the members who had read everything before it. */
	public record MessageSent(TripGroup trip, String senderUserId, List<String> firstUnreadUserIds) {
	}

	/** Staff hid the group, changed the reason, or showed it again. {@code memberUserIds}: with the organiser. */
	public record Moderated(TripGroup trip, List<String> memberUserIds) {
	}
}
