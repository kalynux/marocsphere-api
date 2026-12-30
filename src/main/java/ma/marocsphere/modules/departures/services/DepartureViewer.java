package ma.marocsphere.modules.departures.services;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.IntStream;

import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.cooperatives.models.Cooperative;
import ma.marocsphere.modules.cooperatives.services.CooperativeService;
import ma.marocsphere.modules.departures.dto.DepartureDtos;
import ma.marocsphere.modules.departures.models.Departure;
import ma.marocsphere.modules.departures.models.DepartureSeat;
import ma.marocsphere.modules.departures.models.HostType;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.network.models.Partner;
import ma.marocsphere.modules.network.services.DealService;
import ma.marocsphere.modules.network.services.PartnerService;
import ma.marocsphere.modules.reviews.services.ReviewViewer;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.stereotype.Component;

/** What each reader sees of a departure (D-213): the host reads the names, a traveller only how many people come. */
@Component
public class DepartureViewer {

	private final DepartureService departures;
	private final GuideService guides;
	private final CooperativeService cooperatives;
	private final ArtisanService artisans;
	private final UserService users;
	private final PartnerService partners;
	private final DealService deals;

	public DepartureViewer(DepartureService departures, GuideService guides, CooperativeService cooperatives,
			ArtisanService artisans, UserService users, PartnerService partners, DealService deals) {
		this.departures = departures;
		this.guides = guides;
		this.cooperatives = cooperatives;
		this.artisans = artisans;
		this.users = users;
		this.partners = partners;
		this.deals = deals;
	}

	/** {@code viewerId} null: a visitor, or a host. */
	public List<DepartureDtos.DepartureView> views(String viewerId, List<Departure> list) {
		List<String> guideIds = list.stream().map(Departure::getGuideId).filter(Objects::nonNull).distinct().toList();
		List<String> cooperativeIds = list.stream()
			.map(Departure::getCooperativeId)
			.filter(Objects::nonNull)
			.distinct()
			.toList();
		Map<String, Guide> guideOf = guides.findByIds(guideIds);
		Map<String, Cooperative> cooperativeOf = cooperatives.findByIds(cooperativeIds);
		Map<String, User> people = users.findByIds(guideOf.values().stream().map(Guide::getUserId).toList());
		Map<String, Artisan> artisanOf = artisans.findByIds(list.stream().map(Departure::getArtisanId).filter(Objects::nonNull).toList());
		Map<String, User> artisanUsers = users.findByIds(artisanOf.values().stream().map(Artisan::getUserId).toList());
		Set<String> onSite = departures.hostsOnSite(guideIds, cooperativeIds);
		Map<String, DepartureSeat> mine = departures.seatsOf(viewerId, list.stream().map(Departure::getId).toList());
		Map<String, Partner> sellers = deals.sellersOf(list);
		Map<String, Partner> proposers = partners.findByIds(mine.values().stream().map(DepartureSeat::getProposerId).toList());
		Set<String> receipts = deals.seatsWithReceipt(mine.values().stream().map(DepartureSeat::getId).toList());
		return list.stream().map(d -> {
			DepartureDtos.Host host;
			if (d.getHostType() == HostType.GUIDE) {
				Guide g = guideOf.get(d.getGuideId());
				host = new DepartureDtos.Host(HostType.GUIDE, d.getGuideId(),
						g == null ? null : ReviewViewer.fullName(people.get(g.getUserId())), g == null ? null : g.getCity(),
						onSite.contains(d.getGuideId()));
			}
			else {
				Cooperative c = cooperativeOf.get(d.getCooperativeId());
				host = new DepartureDtos.Host(HostType.COOPERATIVE, d.getCooperativeId(), c == null ? null : c.getName(),
						c == null ? null : c.getCity(), onSite.contains(d.getCooperativeId()));
			}
			Artisan a = artisanOf.get(d.getArtisanId());
			DepartureSeat seat = mine.get(d.getId());
			Partner seller = sellers.get(d.getId());
			Partner proposer = seat == null || seat.getProposerId() == null ? null : proposers.get(seat.getProposerId());
			return new DepartureDtos.DepartureView(d.getId(), host,
					a == null ? null : new DepartureDtos.Artisan(a.getId(), ReviewViewer.fullName(artisanUsers.get(a.getUserId()))),
					d.getStatus(), d.getTitle(), d.getDescription(),
					d.getCity(), d.getMeetingPoint(), d.getStartDate(), d.getStartTime(), d.getEndDate(), d.getDecideBy(),
					d.getMinPeople(), d.getMaxPeople(), d.getPeopleCount(), d.getPricePerPerson(), d.getCurrency(),
					d.getIncluded(), d.getProgramme(), d.getLanguages(),
					host.onSite() && departures.isGoingOn(d) && d.getPeopleCount() < d.getMaxPeople(),
					host.onSite() && departures.isGoingOn(d), departures.isPast(d),
					seat == null ? null : new DepartureDtos.Mine(seat.getStatus(), seat.getPeople(), seat.getNote(),
							departures.isAsked(d, seat), proposer == null ? null : proposer.getName(),
							departures.isReviewable(d, seat), seat.getReview(), receipts.contains(seat.getId())),
					d.getCancelCause(), d.getCancelReason(), d.getCreatedAt(),
					seller == null ? null : new DepartureDtos.Seller(seller.getName(), seller.getLicenceNumber(),
							seller.getLicenceVerifiedOn()),
					d.getPausedAt() != null);
		}).toList();
	}

	public DepartureDtos.DepartureView view(String viewerId, Departure d) {
		return views(viewerId, List.of(d)).getFirst();
	}

	public List<DepartureDtos.SeatView> seats(List<DepartureSeat> list) {
		return staffSeats(list).stream().map(DepartureDtos.StaffSeat::seat).toList();
	}

	public List<DepartureDtos.StaffSeat> staffSeats(List<DepartureSeat> list) {
		Map<String, User> people = users.findByIds(list.stream().map(DepartureSeat::getUserId).toList());
		return list.stream().map(s -> {
			User u = people.get(s.getUserId());
			return new DepartureDtos.StaffSeat(new DepartureDtos.SeatView(s.getId(), ReviewViewer.fullName(u), s.getPeople(),
					s.getNote(), s.getStatus(), s.getStatusAt(), s.getComingAt()), s.getUserId(), u == null ? null : u.getEmail());
		}).toList();
	}

	public List<DepartureDtos.StaffDeparture> staff(List<Departure> list) {
		List<DepartureDtos.DepartureView> views = views(null, list);
		return IntStream.range(0, list.size())
			.mapToObj(i -> new DepartureDtos.StaffDeparture(views.get(i),
					views.get(i).host().onSite() && departures.isGoingOn(list.get(i))))
			.toList();
	}

	public DepartureDtos.StaffDeparture staff(Departure d) {
		return staff(List.of(d)).getFirst();
	}
}
