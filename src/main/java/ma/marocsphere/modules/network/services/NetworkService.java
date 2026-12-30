package ma.marocsphere.modules.network.services;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.Collectors;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.bookings.services.SlotCalculator;
import ma.marocsphere.modules.departures.dto.DepartureDtos;
import ma.marocsphere.modules.departures.models.Departure;
import ma.marocsphere.modules.departures.models.DepartureSeat;
import ma.marocsphere.modules.departures.models.DepartureStatus;
import ma.marocsphere.modules.departures.models.SeatStatus;
import ma.marocsphere.modules.departures.services.DepartureService;
import ma.marocsphere.modules.departures.services.DepartureViewer;
import ma.marocsphere.modules.network.dto.NetworkDtos;
import ma.marocsphere.modules.network.models.DepartureDeal;
import ma.marocsphere.modules.network.models.DepartureReceipt;
import ma.marocsphere.modules.network.models.Partner;
import ma.marocsphere.modules.network.models.PartnerKind;
import ma.marocsphere.modules.network.models.PartnerReport;
import ma.marocsphere.modules.network.models.PriceShare;
import ma.marocsphere.modules.reviews.services.ReviewViewer;
import ma.marocsphere.modules.users.events.AccountEnabledChanged;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;

/** The private page of a partner, what they do on it, and what staff read of all of them (D-216). */
@Service
public class NetworkService {

	/** Departures to come on one page: the first to leave. */
	private static final int MAX_LISTED = 50;

	private final MongoTemplate mongo;
	private final PartnerService partners;
	private final DealService deals;
	private final DepartureService departures;
	private final DepartureViewer viewer;
	private final UserService users;
	private final Clock clock;

	public NetworkService(MongoTemplate mongo, PartnerService partners, DealService deals, DepartureService departures,
			DepartureViewer viewer, UserService users, Clock clock) {
		this.mongo = mongo;
		this.partners = partners;
		this.deals = deals;
		this.departures = departures;
		this.viewer = viewer;
		this.users = users;
		this.clock = clock;
	}

	// ── The private page ─────────────────────────────────────────────────────

	public NetworkDtos.Me me(Partner p) {
		List<DepartureSeat> seats = p.getKind().proposes() ? sentBy(p) : seatsIn(deals.departuresOf(p));
		Set<String> alive = departuresOf(seats).values()
			.stream()
			.filter(d -> d.getStatus() != DepartureStatus.CANCELLED)
			.map(Departure::getId)
			.collect(Collectors.toSet());
		List<DepartureSeat> in = seats.stream()
			.filter(s -> s.getStatus() == SeatStatus.JOINED && alive.contains(s.getDepartureId()))
			.toList();
		return new NetworkDtos.Me(p.getName(), p.getCity(), p.getKind(), p.getCode(), p.getLicenceNumber(),
				p.getCooperativeId(),
				(int) in.stream().map(DepartureSeat::getDepartureId).distinct().count(), people(in), present(in));
	}

	/**
	 * Who proposes reads the departures to come of their city, and those of the last 30 days they sent someone to; an
	 * animator or a cooperative theirs until a week after; an agency those it sells until 90 days after.
	 */
	public List<NetworkDtos.SpaceDeparture> departures(Partner p) {
		List<Departure> list;
		List<DepartureSeat> seats;
		if (p.getKind().proposes()) {
			seats = sentBy(p);
			Map<String, Departure> shown = new HashMap<>();
			departuresOf(seats).values()
				.stream()
				.filter(d -> !d.getEndDate().isBefore(today().minusDays(30)))
				.forEach(d -> shown.put(d.getId(), d));
			String city = p.getKind() == PartnerKind.SHOWCASE ? null : p.getCity();
			departures.page(new DepartureService.Filter(city, null, null, null, null, null),
					PageRequest.of(0, MAX_LISTED, DepartureService.SOONEST)).forEach(d -> shown.put(d.getId(), d));
			list = sorted(shown.values().stream().toList());
		}
		else {
			LocalDate since = today().minusDays(p.getKind() == PartnerKind.AGENCY ? 90 : 7);
			list = sorted(mongo.find(Query.query(Criteria.where("_id").in(deals.departuresOf(p)).and("endDate").gte(since)),
					Departure.class));
			seats = seatsIn(list.stream().map(Departure::getId).toList());
		}
		return views(p, list, seats);
	}

	public NetworkDtos.SpaceDeparture departure(Partner p, String id) {
		return departures(p).stream()
			.filter(d -> d.departure().id().equals(id))
			.findFirst()
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Departure not found"));
	}

	private List<NetworkDtos.SpaceDeparture> views(Partner p, List<Departure> list, List<DepartureSeat> seats) {
		boolean proposes = p.getKind().proposes();
		List<String> ids = list.stream().map(Departure::getId).toList();
		List<DepartureDtos.DepartureView> views = viewer.views(null, list);
		Map<String, DepartureDeal> dealOf = deals.findByIds(ids);
		Map<String, User> people = users.findByIds(seats.stream().map(DepartureSeat::getUserId).toList());
		List<DepartureReceipt> receipts = p.getKind() == PartnerKind.AGENCY ? deals.receipts(ids).stream()
			.filter(r -> p.getId().equals(r.getAgencyId()))
			.toList() : List.of();
		List<NetworkDtos.SpaceDeparture> result = new ArrayList<>();
		for (int i = 0; i < list.size(); i++) {
			Departure d = list.get(i);
			List<DepartureSeat> here = seats.stream()
				.filter(s -> s.getDepartureId().equals(d.getId())
						&& (s.getStatus() == SeatStatus.JOINED || proposes && s.getStatus() == SeatStatus.WAITING))
				.toList();
			List<NetworkDtos.SpaceTraveller> travellers = here.stream().map(s -> {
				User u = people.get(s.getUserId());
				String name = p.getKind() == PartnerKind.AGENCY ? ReviewViewer.fullName(u)
						: u == null || proposes && !s.isNameShared() ? null : u.getFirstName();
				return new NetworkDtos.SpaceTraveller(s.getId(), name, s.getPeople(), s.getStatus(), s.getPresentPeople(),
						receipts.stream()
							.filter(r -> r.getCancelledAt() == null && s.getId().equals(r.getSeatId()))
							.findFirst()
							.map(NetworkDtos.ReceiptView::of)
							.orElse(null));
			}).toList();
			DepartureDeal deal = dealOf.get(d.getId());
			PriceShare.Role own = proposes ? PriceShare.Role.PROPOSER
					: switch (p.getKind()) {
						case ANIMATOR -> PriceShare.Role.ANIMATOR;
						case COOPERATIVE -> PriceShare.Role.WORKSHOP;
						default -> null;
					};
			result.add(new NetworkDtos.SpaceDeparture(views.get(i), deal != null && deal.isAccepted(d.getPricePerPerson()),
					people(here.stream().filter(s -> s.getStatus() == SeatStatus.JOINED).toList()), travellers,
					deal == null ? List.of() : deal.getShares().stream().filter(s -> own == null || s.role() == own).toList(),
					receipts.stream()
						.filter(r -> r.getCancelledAt() != null && r.getDepartureId().equals(d.getId()))
						.map(NetworkDtos.ReceiptView::of)
						.toList(),
					here.stream()
						.filter(s -> s.getReview() != null && (!proposes || s.getReview().forProposer()))
						.map(s -> new NetworkDtos.SpaceReview(s.getReview().rating(), s.getReview().text()))
						.toList()));
		}
		return result;
	}

	// ── What partners do ─────────────────────────────────────────────────────

	public void accept(Partner p, String departureId) {
		requireKind(p, PartnerKind.AGENCY);
		deals.accept(p, departures.require(departureId));
	}

	public void markPresent(Partner p, String departureId, String seatId, int people) {
		if (p.getKind().proposes()) {
			throw forbidden();
		}
		departures.markPresent(requireTheirs(p, departureId), seatId, people);
	}

	/** Who pays is there: they are marked present too, unless someone said how many came. */
	public void receipt(Partner p, String departureId, String seatId, int people) {
		requireKind(p, PartnerKind.AGENCY);
		Departure d = requireTheirs(p, departureId);
		departures.requireDay(d);
		DepartureSeat seat = departures.requireSeat(departureId, seatId);
		deals.issue(p, d, seat, people);
		if (seat.getPresentPeople() == null) {
			mongo.updateFirst(Query.query(Criteria.where("_id").is(seat.getId()).and("presentPeople").is(null)),
					Update.update("presentPeople", people), DepartureSeat.class);
		}
	}

	public void cancelReceipt(Partner p, String receiptId, String reason) {
		requireKind(p, PartnerKind.AGENCY);
		deals.cancelReceipt(p, receiptId, reason);
	}

	public void markPaid(Partner p, String departureId, PriceShare.Role role, LocalDate paidOn) {
		requireKind(p, PartnerKind.AGENCY);
		Departure d = requireTheirs(p, departureId);
		if (paidOn != null) {
			departures.requireDay(d);
		}
		deals.markPaid(p, d, role, paidOn);
	}

	/** About a departure they read on their page. */
	public void report(Partner p, String departureId, String text) {
		departure(p, departureId);
		mongo.insert(new PartnerReport(p.getId(), departureId, text.strip(), clock.instant()));
	}

	private Departure requireTheirs(Partner p, String departureId) {
		Departure d = departures.require(departureId);
		if (!deals.departuresOf(p).contains(d.getId())) {
			throw new AppException(ErrorCode.NOT_FOUND, "Departure not found");
		}
		return d;
	}

	private static void requireKind(Partner p, PartnerKind kind) {
		if (p.getKind() != kind) {
			throw forbidden();
		}
	}

	private static AppException forbidden() {
		return new AppException(ErrorCode.AUTH_FORBIDDEN);
	}

	// ── Staff ────────────────────────────────────────────────────────────────

	public NetworkDtos.StaffDeal deal(String departureId) {
		Departure d = departures.require(departureId);
		DepartureDeal deal = deals.find(d.getId()).orElseGet(() -> new DepartureDeal(d.getId()));
		List<DepartureSeat> seats = departures.seats(d.getId(), true);
		List<String> ids = new ArrayList<>(seats.stream().map(DepartureSeat::getProposerId).toList());
		ids.add(deal.getAgencyId());
		ids.add(deal.getAnimatorId());
		Map<String, Partner> known = partners.findByIds(ids);
		return new NetworkDtos.StaffDeal(staff(deal.getAgencyId(), known), staff(deal.getAnimatorId(), known),
				deal.isAccepted(d.getPricePerPerson()), deal.getAcceptedAt(), deal.getShares(),
				balance(d, deal, d.getMinPeople()), balance(d, deal, d.getMaxPeople()), deals.commissionsAllowed(),
				seats.stream()
					.map(s -> new NetworkDtos.StaffSeatInfo(s.getId(),
							s.getProposerId() == null || !known.containsKey(s.getProposerId()) ? null
									: known.get(s.getProposerId()).getName(),
							s.getPresentPeople(), s.getReview()))
					.toList(),
				deals.receipts(List.of(d.getId())).stream().map(NetworkDtos.ReceiptView::of).toList());
	}

	private static NetworkDtos.StaffPartner staff(String id, Map<String, Partner> known) {
		return id == null || !known.containsKey(id) ? null : NetworkDtos.StaffPartner.of(known.get(id));
	}

	private static NetworkDtos.Balance balance(Departure d, DepartureDeal deal, int people) {
		long income = d.getPricePerPerson() * people;
		long out = deal.getShares().stream().mapToLong(s -> s.forPeople(people)).sum();
		return new NetworkDtos.Balance(people, income, out, income - out);
	}

	/** Those that wait for staff first, then the newest. */
	public Page<NetworkDtos.StaffReport> reports(Boolean open, Pageable paging) {
		Criteria c = open == null ? new Criteria()
				: open ? Criteria.where("closedAt").is(null) : Criteria.where("closedAt").ne(null);
		List<PartnerReport> found = mongo.find(
				Query.query(c).with(paging).with(Sort.by(Sort.Direction.DESC, "createdAt", "_id")), PartnerReport.class);
		return PageableExecutionUtils.getPage(views(found), paging, () -> mongo.count(Query.query(c), PartnerReport.class));
	}

	public NetworkDtos.StaffReport closeReport(String id, String answer) {
		PartnerReport report = ObjectId.isValid(id) ? mongo.findById(id, PartnerReport.class) : null;
		if (report == null) {
			throw new AppException(ErrorCode.NOT_FOUND, "Report not found");
		}
		mongo.updateFirst(Query.query(Criteria.where("_id").is(id).and("closedAt").is(null)),
				new Update().set("closedAt", clock.instant()).set("answer", answer.strip()), PartnerReport.class);
		return views(List.of(mongo.findById(id, PartnerReport.class))).getFirst();
	}

	private List<NetworkDtos.StaffReport> views(List<PartnerReport> list) {
		Map<String, Partner> who = partners.findByIds(list.stream().map(PartnerReport::getPartnerId).toList());
		Map<String, Departure> what = departuresById(list.stream().map(PartnerReport::getDepartureId).toList());
		return list.stream().map(r -> {
			Partner p = who.get(r.getPartnerId());
			Departure d = what.get(r.getDepartureId());
			return new NetworkDtos.StaffReport(r.getId(), r.getPartnerId(), p == null ? null : p.getName(),
					p == null ? null : p.getKind(), r.getDepartureId(), d == null ? null : d.getTitle(),
					d == null ? null : d.getStartDate(), d != null && d.getPausedAt() != null, r.getText(), r.getCreatedAt(),
					r.getClosedAt(), r.getAnswer());
		}).toList();
	}

	/** Of the departures whose first day is between the two, those staff never approved left out. */
	public NetworkDtos.Results results(LocalDate from, LocalDate to) {
		if (to.isBefore(from) || to.isAfter(from.plusYears(1))) {
			throw UserService.invalidField("to", "A year at most, and to is not before from");
		}
		List<Departure> all = mongo.find(Query.query(new Criteria().andOperator(Criteria.where("startDate").gte(from),
				Criteria.where("startDate").lte(to), Criteria.where("approvedAt").ne(null))), Departure.class);
		Map<String, Departure> byId = all.stream().collect(Collectors.toMap(Departure::getId, d -> d));
		List<DepartureSeat> in = seatsIn(byId.keySet().stream().toList()).stream()
			.filter(s -> s.getStatus() == SeatStatus.JOINED
					&& byId.get(s.getDepartureId()).getStatus() != DepartureStatus.CANCELLED)
			.toList();
		Map<String, DepartureDeal> dealOf = deals.findByIds(byId.keySet());
		List<PriceShare> toPay = all.stream()
			.filter(d -> d.getStatus() == DepartureStatus.CONFIRMED && !d.getStartDate().isAfter(today())
					&& dealOf.containsKey(d.getId()) && dealOf.get(d.getId()).isAccepted(d.getPricePerPerson()))
			.flatMap(d -> dealOf.get(d.getId()).getShares().stream())
			.filter(s -> s.amount() > 0 && s.role() != PriceShare.Role.AGENCY)
			.toList();
		List<DepartureReceipt> receipts = deals.receipts(byId.keySet()).stream().filter(r -> r.getCancelledAt() == null).toList();
		List<DepartureSeat> reviewed = in.stream().filter(s -> s.getReview() != null).toList();
		OptionalDouble rating = reviewed.stream().mapToInt(s -> s.getReview().rating()).average();

		Map<String, Set<String>> departuresOf = new HashMap<>();
		Map<String, int[]> counts = new HashMap<>();
		for (DepartureSeat s : in) {
			DepartureDeal deal = dealOf.get(s.getDepartureId());
			List<String> theirs = new ArrayList<>();
			theirs.add(s.getProposerId());
			if (deal != null) {
				theirs.add(deal.getAgencyId());
				theirs.add(deal.getAnimatorId());
			}
			theirs.stream().filter(Objects::nonNull).forEach(id -> {
				departuresOf.computeIfAbsent(id, k -> new HashSet<>()).add(s.getDepartureId());
				int[] n = counts.computeIfAbsent(id, k -> new int[2]);
				n[0] += s.getPeople();
				n[1] += s.getPresentPeople() == null ? 0 : s.getPresentPeople();
			});
		}
		List<NetworkDtos.PartnerResult> partnerResults = partners.findByIds(counts.keySet())
			.values()
			.stream()
			.map(p -> new NetworkDtos.PartnerResult(p.getId(), p.getName(), p.getKind(), departuresOf.get(p.getId()).size(),
					counts.get(p.getId())[0], counts.get(p.getId())[1]))
			.sorted(Comparator.comparing(NetworkDtos.PartnerResult::people).reversed()
				.thenComparing(NetworkDtos.PartnerResult::name))
			.toList();
		ZoneId zone = SlotCalculator.ZONE;
		return new NetworkDtos.Results(all.size(), (int) all.stream().filter(d -> d.getConfirmedAt() != null).count(),
				(int) all.stream().filter(d -> d.getStatus() == DepartureStatus.CANCELLED).count(), people(in), present(in),
				toPay.size(), (int) toPay.stream().filter(s -> s.paidOn() != null).count(), receipts.size(),
				receipts.stream().mapToLong(DepartureReceipt::getTotal).sum(), reviewed.size(),
				rating.isPresent() ? rating.getAsDouble() : null,
				(int) reviewed.stream().filter(s -> !s.getReview().priceAsShown()).count(),
				mongo.count(Query.query(Criteria.where("closedAt").is(null)), PartnerReport.class),
				mongo.count(Query.query(Criteria.where("publishedAt").gte(from.atStartOfDay(zone).toInstant())
					.lt(to.plusDays(1).atStartOfDay(zone).toInstant())), Collections.PASSPORTS),
				partnerResults);
	}

	/** The seats of a closed account are gone with it; its receipts stay in the agency's accounts, without the person. */
	@EventListener
	public void onAccountEnabledChanged(AccountEnabledChanged event) {
		if (event.role() == Role.CLIENT && !event.enabled()
				&& users.findById(event.userId()).map(User::getStatus).orElse(null) == UserStatus.CLOSED) {
			deals.forget(event.userId());
		}
	}

	// ── Inside ───────────────────────────────────────────────────────────────

	private List<DepartureSeat> sentBy(Partner p) {
		return mongo.find(Query.query(Criteria.where("proposerId").is(p.getId())).with(Sort.by("statusAt", "_id")),
				DepartureSeat.class);
	}

	private List<DepartureSeat> seatsIn(List<String> departureIds) {
		return departureIds.isEmpty() ? List.of()
				: mongo.find(Query.query(Criteria.where("departureId").in(departureIds)).with(Sort.by("statusAt", "_id")),
						DepartureSeat.class);
	}

	private Map<String, Departure> departuresOf(List<DepartureSeat> seats) {
		return departuresById(seats.stream().map(DepartureSeat::getDepartureId).toList());
	}

	private Map<String, Departure> departuresById(List<String> ids) {
		return ids.isEmpty() ? Map.of()
				: mongo.find(Query.query(Criteria.where("_id").in(ids)), Departure.class)
					.stream()
					.collect(Collectors.toMap(Departure::getId, d -> d));
	}

	private static List<Departure> sorted(List<Departure> list) {
		return list.stream().sorted(Comparator.comparing(Departure::getStartDate).thenComparing(Departure::getId)).toList();
	}

	private static int people(List<DepartureSeat> seats) {
		return seats.stream().mapToInt(DepartureSeat::getPeople).sum();
	}

	private static int present(List<DepartureSeat> seats) {
		return seats.stream().map(DepartureSeat::getPresentPeople).filter(Objects::nonNull).mapToInt(n -> n).sum();
	}

	private LocalDate today() {
		return LocalDate.ofInstant(clock.instant(), SlotCalculator.ZONE);
	}
}
