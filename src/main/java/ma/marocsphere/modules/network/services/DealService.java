package ma.marocsphere.modules.network.services;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import ma.marocsphere.config.NetworkProperties;
import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.bookings.services.SlotCalculator;
import ma.marocsphere.modules.departures.models.Departure;
import ma.marocsphere.modules.departures.models.DepartureSeat;
import ma.marocsphere.modules.departures.models.DepartureStatus;
import ma.marocsphere.modules.network.dto.NetworkDtos;
import ma.marocsphere.modules.network.models.DepartureDeal;
import ma.marocsphere.modules.network.models.DepartureReceipt;
import ma.marocsphere.modules.network.models.Partner;
import ma.marocsphere.modules.network.models.PartnerKind;
import ma.marocsphere.modules.network.models.PriceShare;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * Who sells a departure and how its price is shared (D-216). MarocSphere takes no money: the agency writes here what it
 * received and what it paid.
 */
@Service
public class DealService {

	private final MongoTemplate mongo;
	private final Transactions transactions;
	private final PartnerService partners;
	private final NetworkProperties settings;
	private final Clock clock;

	public DealService(MongoTemplate mongo, Transactions transactions, PartnerService partners, NetworkProperties settings,
			Clock clock) {
		this.mongo = mongo;
		this.transactions = transactions;
		this.partners = partners;
		this.settings = settings;
		this.clock = clock;
	}

	// ── Reading ──────────────────────────────────────────────────────────────

	public Optional<DepartureDeal> find(String departureId) {
		return Optional.ofNullable(mongo.findById(departureId, DepartureDeal.class));
	}

	public Map<String, DepartureDeal> findByIds(Collection<String> departureIds) {
		return departureIds.isEmpty() ? Map.of()
				: mongo.find(Query.query(Criteria.where("_id").in(departureIds)), DepartureDeal.class)
					.stream()
					.collect(Collectors.toMap(DepartureDeal::getId, Function.identity()));
	}

	/** The departures an agency sells, or an animator or a cooperative receives. */
	public List<String> departuresOf(Partner p) {
		if (p.getKind() == PartnerKind.COOPERATIVE) {
			return mongo
				.find(Query.query(Criteria.where("cooperativeId").is(p.getCooperativeId()).and("approvedAt").ne(null)), Departure.class)
				.stream()
				.map(Departure::getId)
				.toList();
		}
		return mongo
			.find(Query.query(Criteria.where(p.getKind() == PartnerKind.AGENCY ? "agencyId" : "animatorId").is(p.getId())),
					DepartureDeal.class)
			.stream()
			.map(DepartureDeal::getId)
			.toList();
	}

	/** By departure: the agency that agreed to sell it at its price, while it may. */
	public Map<String, Partner> sellersOf(List<Departure> list) {
		Map<String, DepartureDeal> deals = findByIds(list.stream().map(Departure::getId).toList());
		Map<String, Partner> agencies = partners.findByIds(deals.values().stream().map(DepartureDeal::getAgencyId).toList());
		Map<String, Partner> sellers = new HashMap<>();
		for (Departure d : list) {
			DepartureDeal deal = deals.get(d.getId());
			Partner agency = deal == null || deal.getAgencyId() == null || !deal.isAccepted(d.getPricePerPerson()) ? null
					: agencies.get(deal.getAgencyId());
			if (agency != null && agency.isActive()) {
				sellers.put(d.getId(), agency);
			}
		}
		return sellers;
	}

	/** The cancelled ones too, the first given first. */
	public List<DepartureReceipt> receipts(Collection<String> departureIds) {
		return departureIds.isEmpty() ? List.of()
				: mongo.find(Query.query(Criteria.where("departureId").in(departureIds)).with(Sort.by("issuedAt", "_id")),
						DepartureReceipt.class);
	}

	public Set<String> seatsWithReceipt(Collection<String> seatIds) {
		return seatIds.isEmpty() ? Set.of()
				: mongo.find(Query.query(Criteria.where("liveSeatId").in(seatIds)), DepartureReceipt.class)
					.stream()
					.map(DepartureReceipt::getSeatId)
					.collect(Collectors.toSet());
	}

	public NetworkDtos.ReceiptView receiptOf(String userId, Departure d) {
		return mongo
			.find(Query.query(Criteria.where("departureId").is(d.getId()).and("userId").is(userId).and("cancelledAt").is(null)),
					DepartureReceipt.class)
			.stream()
			.findFirst()
			.map(NetworkDtos.ReceiptView::of)
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "No receipt yet"));
	}

	// ── Staff ────────────────────────────────────────────────────────────────

	public DepartureDeal write(Departure d, NetworkDtos.DealRequest req) {
		DepartureDeal deal = find(d.getId()).orElseGet(() -> new DepartureDeal(d.getId()));
		String agencyId = blankToNull(req.agencyId());
		String animatorId = blankToNull(req.animatorId());
		boolean sameAgency = Objects.equals(agencyId, deal.getAgencyId());
		if (!sameAgency && receipts(List.of(d.getId())).stream().anyMatch(r -> r.getCancelledAt() == null)) {
			throw new AppException(ErrorCode.CONFLICT, "Its agency already gave receipts");
		}
		if (agencyId != null && !sameAgency) {
			Partner agency = ready("agencyId", agencyId, PartnerKind.AGENCY);
			if (agency.getLicenceVerifiedOn() == null) {
				throw new AppException(ErrorCode.NETWORK_PARTNER_NOT_READY);
			}
		}
		if (animatorId != null && !animatorId.equals(deal.getAnimatorId())) {
			Partner animator = ready("animatorId", animatorId, PartnerKind.ANIMATOR);
			if (animator.getTrainedOn() == null) {
				throw new AppException(ErrorCode.NETWORK_PARTNER_NOT_READY);
			}
		}
		List<PriceShare> shares = shares(deal.getShares(), req.shares());
		if (!sameAgency || !amounts(shares).equals(amounts(deal.getShares()))) {
			deal.withdrawAgreement();
		}
		deal.setAgencyId(agencyId);
		deal.setAnimatorId(animatorId);
		deal.setShares(shares);
		return save(deal);
	}

	private Partner ready(String field, String id, PartnerKind kind) {
		Partner p = partners.require(id);
		if (p.getKind() != kind) {
			throw UserService.invalidField(field, "This partner does something else");
		}
		if (!p.isActive()) {
			throw new AppException(ErrorCode.NETWORK_PARTNER_NOT_READY);
		}
		return p;
	}

	private List<PriceShare> shares(List<PriceShare> before, List<NetworkDtos.ShareRequest> asked) {
		if (asked.stream().map(NetworkDtos.ShareRequest::role).distinct().count() != asked.size()) {
			throw UserService.invalidField("shares", "Each role once");
		}
		List<PriceShare> shares = new ArrayList<>();
		for (NetworkDtos.ShareRequest s : asked) {
			if (s.role().isCommission() && s.amount() > 0 && !settings.commissionsAllowed()) {
				throw new AppException(ErrorCode.NETWORK_COMMISSION_NOT_ALLOWED);
			}
			LocalDate paidOn = before.stream()
				.filter(b -> b.role() == s.role() && b.amount() == s.amount() && b.per() == s.per())
				.map(PriceShare::paidOn)
				.filter(Objects::nonNull)
				.findFirst()
				.orElse(null);
			// A commission is always told to the traveller.
			shares.add(new PriceShare(s.role(), s.amount(), s.per(), s.shown() || s.role().isCommission(), paidOn));
		}
		shares.sort(Comparator.comparing(PriceShare::role));
		return shares;
	}

	private static List<String> amounts(List<PriceShare> shares) {
		return shares.stream().map(s -> s.role() + ":" + s.amount() + ":" + s.per()).toList();
	}

	public boolean commissionsAllowed() {
		return settings.commissionsAllowed();
	}

	// ── The agency ───────────────────────────────────────────────────────────

	/** It agrees to sell this departure at its price, and to pay the others these amounts. */
	public void accept(Partner agency, Departure d) {
		DepartureDeal deal = requireSold(agency, d);
		if (deal.isAccepted(d.getPricePerPerson())) {
			return;
		}
		if (d.getStatus() == DepartureStatus.CANCELLED || agency.getLicenceVerifiedOn() == null) {
			throw new AppException(ErrorCode.NETWORK_PARTNER_NOT_READY);
		}
		deal.accept(clock.instant(), d.getPricePerPerson());
		save(deal);
	}

	/** The traveller paid the agency, for {@code people} of them. The caller checked that it is the day. */
	public DepartureReceipt issue(Partner agency, Departure d, DepartureSeat seat, int people) {
		DepartureDeal deal = requireAccepted(agency, d);
		if (people < 1 || people > seat.getPeople()) {
			throw UserService.invalidField("people", "1 to " + seat.getPeople());
		}
		if (!seatsWithReceipt(List.of(seat.getId())).isEmpty()) {
			throw new AppException(ErrorCode.NETWORK_RECEIPT_EXISTS);
		}
		Partner proposer = seat.getProposerId() == null ? null
				: partners.findByIds(List.of(seat.getProposerId())).get(seat.getProposerId());
		List<DepartureReceipt.Line> lines = new ArrayList<>();
		if (proposer != null) {
			PriceShare theirs = deal.getShares().stream().filter(s -> s.role() == PriceShare.Role.PROPOSER).findFirst()
				.orElse(new PriceShare(PriceShare.Role.PROPOSER, 0, PriceShare.Per.PERSON, true, null));
			lines.add(new DepartureReceipt.Line(theirs.role(), proposer.getName(), theirs.amount(), theirs.per()));
		}
		deal.getShares()
			.stream()
			.filter(s -> s.shown() && s.role() != PriceShare.Role.PROPOSER && s.amount() > 0)
			.forEach(s -> lines.add(new DepartureReceipt.Line(s.role(), null, s.amount(), s.per())));
		try {
			return transactions.writeAgainOnConflict(() -> {
				Partner counted = mongo.findAndModify(Query.query(Criteria.where("_id").is(agency.getId())),
						new Update().inc("receiptCount", 1).inc("version", 1), FindAndModifyOptions.options().returnNew(true),
						Partner.class);
				return mongo.insert(new DepartureReceipt(
						agency.getCode() + "-" + String.format(Locale.ROOT, "%05d", counted.getReceiptCount()),
						d.getId(), seat.getId(), seat.getUserId(), agency, d.getTitle(), people, d.getPricePerPerson(),
						d.getCurrency(), lines, clock.instant()));
			});
		}
		catch (DuplicateKeyException ex) {
			throw new AppException(ErrorCode.NETWORK_RECEIPT_EXISTS);
		}
	}

	/** It stays in the list with its reason. */
	public void cancelReceipt(Partner agency, String receiptId, String reason) {
		if (!ObjectId.isValid(receiptId) || mongo.updateFirst(
				Query.query(Criteria.where("_id").is(receiptId).and("agencyId").is(agency.getId()).and("cancelledAt").is(null)),
				new Update().set("cancelledAt", clock.instant()).set("cancelReason", reason.strip()).unset("liveSeatId"),
				DepartureReceipt.class).getModifiedCount() == 0) {
			throw new AppException(ErrorCode.NOT_FOUND, "Receipt not found");
		}
	}

	/** {@code paidOn} null: not paid after all. */
	public void markPaid(Partner agency, Departure d, PriceShare.Role role, LocalDate paidOn) {
		DepartureDeal deal = requireAccepted(agency, d);
		if (paidOn != null && paidOn.isAfter(LocalDate.ofInstant(clock.instant(), SlotCalculator.ZONE))) {
			throw UserService.invalidField("paidOn", "Not a day to come");
		}
		if (deal.getShares().stream().noneMatch(s -> s.role() == role && s.amount() > 0)) {
			throw UserService.invalidField("role", "Nothing to pay");
		}
		deal.setShares(deal.getShares().stream().map(s -> s.role() == role ? s.paid(paidOn) : s).toList());
		save(deal);
	}

	private DepartureDeal requireSold(Partner agency, Departure d) {
		return find(d.getId()).filter(deal -> agency.getId().equals(deal.getAgencyId()))
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Departure not found"));
	}

	private DepartureDeal requireAccepted(Partner agency, Departure d) {
		DepartureDeal deal = requireSold(agency, d);
		if (!deal.isAccepted(d.getPricePerPerson())) {
			throw new AppException(ErrorCode.NETWORK_NOT_ACCEPTED);
		}
		return deal;
	}

	/** In the transaction that closes a traveller's account: the agency keeps its accounts, without the person. */
	void forget(String userId) {
		mongo.updateMulti(Query.query(Criteria.where("userId").is(userId)), new Update().unset("userId"),
				DepartureReceipt.class);
	}

	private DepartureDeal save(DepartureDeal deal) {
		try {
			return mongo.save(deal);
		}
		catch (OptimisticLockingFailureException | DuplicateKeyException ex) {
			throw new AppException(ErrorCode.CONFLICT, "This changed meanwhile: reload and try again");
		}
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.strip();
	}
}
