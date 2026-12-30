package ma.marocsphere.modules.stats.services;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.LongSupplier;

import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.bookings.services.SlotCalculator;
import ma.marocsphere.modules.departures.models.Departure;
import ma.marocsphere.modules.departures.models.DepartureStatus;
import ma.marocsphere.modules.departures.services.DepartureService;
import ma.marocsphere.modules.guides.models.CertificationStatus;
import ma.marocsphere.modules.network.models.PartnerKind;
import ma.marocsphere.modules.network.services.DealService;
import ma.marocsphere.modules.orders.models.OrderStatus;
import ma.marocsphere.modules.payouts.models.PayoutStatus;
import ma.marocsphere.modules.staff.services.StaffAccess;
import ma.marocsphere.modules.stats.dto.TodoDtos;
import ma.marocsphere.modules.stats.dto.TodoDtos.TodoKind;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/** What waits for the staff member who asks (D-217): a line shows only with the permission to deal with it. */
@Service
public class TodoService {

	private static final int NEXT = 6;

	private static final int DAYS_LEFT = 7;

	private final MongoTemplate mongo;
	private final DepartureService departures;
	private final DealService deals;
	private final StaffAccess staff;
	private final Clock clock;

	public TodoService(MongoTemplate mongo, DepartureService departures, DealService deals, StaffAccess staff, Clock clock) {
		this.mongo = mongo;
		this.departures = departures;
		this.deals = deals;
		this.staff = staff;
		this.clock = clock;
	}

	public TodoDtos.Todo todo() {
		List<Departure> current = departures.current();
		Set<String> sold = deals.sellersOf(current).keySet();
		Set<String> hosts = departures.hostsOnSite(ids(current, Departure::getGuideId), ids(current, Departure::getCooperativeId));
		LocalDate soon = LocalDate.ofInstant(clock.instant(), SlotCalculator.ZONE).plusDays(DAYS_LEFT);
		List<TodoDtos.TodoItem> items = new ArrayList<>();
		add(items, TodoKind.REPORT, Permission.REPORTS_HANDLE,
				() -> count(Collections.REPORT_CASES, Criteria.where("open").is(true)));
		add(items, TodoKind.PARTNER_REPORT, Permission.COOPERATIVES_EDIT,
				() -> count(Collections.PARTNER_REPORTS, Criteria.where("closedAt").is(null)));
		add(items, TodoKind.ORDER_LATE, Permission.ORDERS_VIEW, () -> count(Collections.ORDERS,
				Criteria.where("status").is(OrderStatus.TO_SHIP.name()).and("shipBy").lt(clock.instant())));
		add(items, TodoKind.DELIVERY_FAILED, Permission.SHIPMENTS_MANAGE,
				() -> count(Collections.ORDERS, Criteria.where("status").is(OrderStatus.DELIVERY_FAILED.name())));
		add(items, TodoKind.DEPARTURE_TO_READ, Permission.COMMUNITY_MODERATE,
				() -> count(Collections.DEPARTURES, Criteria.where("status").is(DepartureStatus.PROPOSED.name())));
		add(items, TodoKind.DEPARTURE_SHORT, Permission.COMMUNITY_VIEW, () -> current.stream()
			.filter(d -> d.getStatus() == DepartureStatus.OPEN && d.getPeopleCount() < d.getMinPeople()
					&& !d.getDecideBy().isAfter(soon))
			.count());
		add(items, TodoKind.DEPARTURE_WITHOUT_AGENCY, Permission.COOPERATIVES_EDIT,
				() -> current.stream().filter(d -> !sold.contains(d.getId())).count());
		add(items, TodoKind.GUIDE_TO_CERTIFY, Permission.GUIDES_CERTIFY, () -> count(Collections.GUIDES,
				Criteria.where("certificationStatus").is(CertificationStatus.PENDING.name()).and("accountEnabled").is(true)));
		add(items, TodoKind.APPLICATION, Permission.COOPERATIVES_EDIT,
				() -> count(Collections.PARTNER_APPLICATIONS, new Criteria()));
		add(items, TodoKind.LICENCE_TO_CHECK, Permission.COOPERATIVES_EDIT, () -> count(Collections.NETWORK_PARTNERS,
				active().and("kind").is(PartnerKind.AGENCY.name()).and("licenceVerifiedOn").is(null)));
		add(items, TodoKind.ANIMATOR_TO_TRAIN, Permission.COOPERATIVES_EDIT, () -> count(Collections.NETWORK_PARTNERS,
				active().and("kind").is(PartnerKind.ANIMATOR.name()).and("trainedOn").is(null)));
		add(items, TodoKind.PARTNER_WITHOUT_LINK, Permission.COOPERATIVES_EDIT,
				() -> count(Collections.NETWORK_PARTNERS, active().and("keyAt").is(null)));
		add(items, TodoKind.PAYOUT, Permission.PAYOUTS_MANAGE,
				() -> count(Collections.PAYOUTS, Criteria.where("status").is(PayoutStatus.PENDING.name())));
		return new TodoDtos.Todo(clock.instant(), items, !staff.has(Permission.COMMUNITY_VIEW) ? null
				: current.stream()
					.limit(NEXT)
					.map(d -> new TodoDtos.NextDeparture(d.getId(), d.getTitle(), d.getCity(), d.getStartDate(), d.getStartTime(),
							d.getStatus(), d.getDecideBy(), d.getPeopleCount(), d.getMinPeople(), d.getMaxPeople(),
							sold.contains(d.getId()), d.getPausedAt() != null,
							hosts.contains(d.getGuideId() == null ? d.getCooperativeId() : d.getGuideId())))
					.toList());
	}

	private static List<String> ids(List<Departure> list, Function<Departure, String> id) {
		return list.stream().map(id).filter(Objects::nonNull).distinct().toList();
	}

	private void add(List<TodoDtos.TodoItem> items, TodoKind kind, Permission permission, LongSupplier count) {
		long n = staff.has(permission) ? count.getAsLong() : 0;
		if (n > 0) {
			items.add(new TodoDtos.TodoItem(kind, n));
		}
	}

	private static Criteria active() {
		return Criteria.where("suspendedAt").is(null);
	}

	private long count(String collection, Criteria criteria) {
		return mongo.count(Query.query(criteria), collection);
	}
}
