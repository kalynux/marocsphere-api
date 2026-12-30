package ma.marocsphere.modules.trips.services;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import ma.marocsphere.modules.itineraries.dto.ItineraryDtos;
import ma.marocsphere.modules.reviews.services.ReviewViewer;
import ma.marocsphere.modules.trips.dto.TripDtos;
import ma.marocsphere.modules.trips.models.TripGroup;
import ma.marocsphere.modules.trips.models.TripMember;
import ma.marocsphere.modules.trips.models.TripMemberStatus;
import ma.marocsphere.modules.trips.models.TripMessage;
import ma.marocsphere.modules.trips.models.TripProposal;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.stereotype.Component;

/** What each reader sees of a travel group (D-212): between travellers, a first name and an initial, nothing else. */
@Component
public class TripViewer {

	private final TripService trips;
	private final TripProposalService proposals;
	private final UserService users;

	public TripViewer(TripService trips, TripProposalService proposals, UserService users) {
		this.trips = trips;
		this.proposals = proposals;
		this.users = users;
	}

	/** {@code viewerId} null: a visitor, who does not read who travels when. */
	public List<TripDtos.TripView> views(String viewerId, List<TripGroup> list) {
		Map<String, User> people = viewerId == null ? Map.of()
				: users.findByIds(list.stream().map(TripGroup::getOrganiserUserId).toList());
		Map<String, TripMember> mine = trips.membershipsOf(viewerId, list.stream().map(TripGroup::getId).toList());
		return list.stream().map(t -> {
			TripMember me = mine.get(t.getId());
			boolean member = me != null && me.getStatus() == TripMemberStatus.MEMBER;
			return new TripDtos.TripView(t.getId(), t.getTitle(), t.getDescription(), t.getCity(), t.getStartDate(),
					t.getEndDate(), t.getPlaces(), t.getMemberCount(), t.getLanguages(), t.getInterestGroupId(),
					t.getStatus(), trips.isPast(t), ReviewViewer.shortName(people.get(t.getOrganiserUserId())),
					me == null ? null : me.getStatus(), t.getOrganiserUserId().equals(viewerId),
					member ? me.getUnread() : 0, member && me.isChangeToAccept(), member ? t.getHiddenReason() : null, t.getCreatedAt());
		}).toList();
	}

	public TripDtos.TripView view(String viewerId, TripGroup trip) {
		return views(viewerId, List.of(trip)).getFirst();
	}

	public List<TripDtos.MemberView> members(String viewerId, List<TripMember> list) {
		Map<String, User> people = people(list.stream().map(TripMember::getUserId).toList());
		return list.stream()
			.map(m -> new TripDtos.MemberView(m.getId(), ReviewViewer.shortName(people.get(m.getUserId())),
					m.isOrganiser(), m.getUserId().equals(viewerId), m.getStatus(),
					m.getStatus() == TripMemberStatus.REQUESTED ? m.getNote() : null, m.isChangeToAccept(), m.getStatusAt()))
			.toList();
	}

	public List<TripDtos.MessageView> messages(String viewerId, List<TripMessage> list) {
		Map<String, User> people = people(list.stream().map(TripMessage::getSenderUserId).toList());
		return list.stream()
			.map(m -> new TripDtos.MessageView(m.getId(), m.getMemberId(),
					ReviewViewer.shortName(people.get(m.getSenderUserId())), m.getSenderUserId().equals(viewerId),
					m.isHidden() ? null : m.getBody(), m.isHidden(), m.getCreatedAt()))
			.toList();
	}

	public List<TripDtos.ProposalView> proposals(String viewerId, List<TripProposal> list) {
		Map<String, User> people = people(list.stream().map(TripProposal::getUserId).toList());
		List<ItineraryDtos.StopView> targets = proposals.views(list);
		List<TripDtos.ProposalView> views = new ArrayList<>();
		for (int i = 0; i < list.size(); i++) {
			TripProposal p = list.get(i);
			ItineraryDtos.StopView s = targets.get(i);
			views.add(new TripDtos.ProposalView(p.getId(), p.getDay(), p.getKind(), p.getRefId(), s.title(), p.getNote(),
					s.available(), s.latitude(), s.longitude(), ReviewViewer.shortName(people.get(p.getUserId())),
					p.getUserId().equals(viewerId), p.getVoterUserIds().size(), p.getVoterUserIds().contains(viewerId),
					p.isKept()));
		}
		return views;
	}

	public List<TripDtos.StaffTrip> staff(List<TripGroup> list) {
		Map<String, User> people = people(list.stream().map(TripGroup::getOrganiserUserId).toList());
		Map<String, Long> requests = trips.requests(list.stream().map(TripGroup::getId).toList());
		return list.stream()
			.map(t -> new TripDtos.StaffTrip(t.getId(), t.getTitle(), t.getDescription(), t.getCity(), t.getStartDate(),
					t.getEndDate(), t.getPlaces(), t.getMemberCount(), t.getLanguages(), t.getStatus(), trips.isListed(t),
					person(t.getOrganiserUserId(), people), requests.getOrDefault(t.getId(), 0L), t.getHiddenAt(),
					t.getHiddenReason(), t.getHiddenBy(), t.getCreatedAt()))
			.toList();
	}

	public TripDtos.StaffTrip staff(TripGroup trip) {
		return staff(List.of(trip)).getFirst();
	}

	public List<TripDtos.StaffMember> staffMembers(List<TripMember> list) {
		Map<String, User> people = people(list.stream().map(TripMember::getUserId).toList());
		return list.stream()
			.map(m -> new TripDtos.StaffMember(m.getId(), person(m.getUserId(), people), m.isOrganiser(), m.getStatus(),
					m.getStatusAt()))
			.toList();
	}

	private Map<String, User> people(Collection<String> ids) {
		return users.findByIds(ids);
	}

	private TripDtos.StaffPerson person(String userId, Map<String, User> people) {
		User u = people.get(userId);
		return new TripDtos.StaffPerson(userId, u == null ? null : users.profileId(u).orElse(null),
				ReviewViewer.fullName(u), u == null ? null : u.getEmail(), u != null && u.isEnabled());
	}
}
