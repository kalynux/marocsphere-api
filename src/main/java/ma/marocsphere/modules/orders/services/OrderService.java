package ma.marocsphere.modules.orders.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import ma.marocsphere.config.OrderProperties;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.Address;
import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.jobs.JobRuns;
import ma.marocsphere.core.reminders.Reminders;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.cart.services.CartService;
import ma.marocsphere.modules.catalog.services.ProductService;
import ma.marocsphere.modules.clients.services.ClientService;
import ma.marocsphere.modules.orders.dto.OrderDtos;
import ma.marocsphere.modules.orders.events.OrderEvents;
import ma.marocsphere.modules.orders.models.Order;
import ma.marocsphere.modules.orders.models.OrderPaymentStatus;
import ma.marocsphere.modules.orders.models.OrderStatus;
import ma.marocsphere.modules.orders.repositories.OrderRepository;
import ma.marocsphere.modules.payments.events.PaymentEvents;
import ma.marocsphere.modules.payments.models.Payment;
import ma.marocsphere.modules.payments.models.PaymentStatus;
import ma.marocsphere.modules.payments.services.PaymentService;
import ma.marocsphere.modules.shipping.carriers.ShippingCarrier;
import ma.marocsphere.modules.shipping.events.ShippingEvents;
import ma.marocsphere.modules.shipping.models.Shipment;
import ma.marocsphere.modules.shipping.services.ShipmentService;
import ma.marocsphere.modules.users.events.AccountEnabledChanged;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;

/**
 * An order's life after checkout (3.13, ADR-002 D-4, D-43, D-44).
 *
 * <ul>
 *   <li>Paid ({@code payment_intent.succeeded}): {@code TO_SHIP}, to be shipped within
 *       {@code ORDER_SHIP_DAYS}, and the products leave the cart. Paid after the checkout was
 *       cancelled: refunded in full at once.</li>
 *   <li>Not paid in time, or the payment failed: {@code CANCELLED}, the stock goes back.</li>
 *   <li>Until it ships, the client, the artisan or the team may cancel it: everything is
 *       refunded and the stock goes back (D-44). Not shipped by {@code shipBy}: the same, by the
 *       job.</li>
 *   <li>Shipped by the artisan (a label and a pick-up booked with the carrier), then moved by the
 *       carrier's tracking: delivered, a delivery problem, or back with the artisan.</li>
 *   <li>No returns (D-44): the team refunds a damaged or lost parcel ({@code ORDERS_REFUND}).</li>
 * </ul>
 *
 * A refund lowers the artisan's earning (EarningService). Payment calls go out after the move is
 * written, and the move is undone if they fail, like bookings.
 */
@Service
public class OrderService {

	private static final Logger log = LoggerFactory.getLogger(OrderService.class);

	public static final String SYSTEM = "SYSTEM";

	/** The artisan is reminded this long before {@code shipBy} (D-90). */
	static final Duration SHIP_REMINDER = Duration.ofHours(24);

	static final int JOB_BATCH = 200;

	/** A staff refund is allowed on these: the parcel left (or the order was cancelled with money left). */
	static final Set<OrderStatus> REFUNDABLE = EnumSet.of(OrderStatus.SHIPPED, OrderStatus.DELIVERED,
			OrderStatus.DELIVERY_FAILED, OrderStatus.RETURNED, OrderStatus.CANCELLED);

	/** Done: nothing more happens to the order, so a closed client's address can go. */
	static final Set<OrderStatus> FINAL = EnumSet.of(OrderStatus.DELIVERED, OrderStatus.RETURNED,
			OrderStatus.CANCELLED);

	/** Who is acting: their account and role, or {@link #SYSTEM} for a job. */
	public record Actor(String userId, String role) {

		static final Actor JOB = new Actor(null, SYSTEM);
	}

	private final OrderRepository orders;
	private final MongoTemplate mongo;
	private final PaymentService payments;
	private final ShipmentService shipments;
	private final ProductService products;
	private final CartService carts;
	private final ClientService clients;
	private final ArtisanService artisans;
	private final UserService users;
	private final OrderProperties properties;
	private final ApplicationEventPublisher events;
	private final Transactions transactions;
	private final Reminders reminders;
	private final Clock clock;

	public OrderService(OrderRepository orders, MongoTemplate mongo, PaymentService payments, ShipmentService shipments,
			ProductService products, CartService carts, ClientService clients, ArtisanService artisans,
			UserService users, OrderProperties properties, ApplicationEventPublisher events, Transactions transactions,
			Reminders reminders, Clock clock) {
		this.orders = orders;
		this.mongo = mongo;
		this.payments = payments;
		this.shipments = shipments;
		this.products = products;
		this.carts = carts;
		this.clients = clients;
		this.artisans = artisans;
		this.users = users;
		this.properties = properties;
		this.events = events;
		this.transactions = transactions;
		this.reminders = reminders;
		this.clock = clock;
	}

	// ── Reading ──────────────────────────────────────────────────────────────

	public record Filter(OrderStatus status, String clientId, String artisanId, String checkoutId, String reference) {
	}

	public Page<Order> page(Filter f, Pageable pageable) {
		Criteria c = new Criteria();
		if (f.status() != null) {
			c = c.and("status").is(f.status());
		}
		if (f.clientId() != null) {
			c = c.and("clientId").is(UserService.validId(f.clientId(), "clientId"));
		}
		if (f.artisanId() != null) {
			c = c.and("artisanId").is(UserService.validId(f.artisanId(), "artisanId"));
		}
		if (f.checkoutId() != null) {
			c = c.and("checkoutId").is(UserService.validId(f.checkoutId(), "checkoutId"));
		}
		if (f.reference() != null && !f.reference().isBlank()) {
			c = c.and("reference").is(f.reference().trim().toUpperCase());
		}
		Query q = Query.query(c);
		Query count = Query.of(q).limit(0).skip(0);
		return PageableExecutionUtils.getPage(mongo.find(q.with(pageable), Order.class), pageable,
				() -> mongo.count(count, Order.class));
	}

	public Order require(String id) {
		return find(id).orElseThrow(OrderService::notFound);
	}

	public Optional<Order> find(String id) {
		return id == null || !ObjectId.isValid(id) ? Optional.empty() : orders.findById(id);
	}

	/** The signed-in client's order, else 404. */
	public Order clientOrder(String userId, String id) {
		String clientId = clients.requireOwn(userId).getId();
		return find(id).filter(o -> o.getClientId().equals(clientId)).orElseThrow(OrderService::notFound);
	}

	/** The signed-in artisan's order, else 404. An unpaid order is not theirs to see yet. */
	public Order artisanOrder(String userId, String id) {
		String artisanId = artisans.requireOwn(userId).getId();
		return find(id).filter(o -> o.getArtisanId().equals(artisanId) && o.getStatus() != OrderStatus.AWAITING_PAYMENT
				&& !(o.getStatus() == OrderStatus.CANCELLED && o.getPaidAt() == null))
			.orElseThrow(OrderService::notFound);
	}

	public String clientIdOf(String userId) {
		return clients.requireOwn(userId).getId();
	}

	public String artisanIdOf(String userId) {
		return artisans.requireOwn(userId).getId();
	}

	/** The artisan's orders: only paid ones (an unpaid checkout is not theirs to act on). */
	public Page<Order> artisanPage(String userId, OrderStatus status, Pageable pageable) {
		if (status == OrderStatus.AWAITING_PAYMENT) {
			return Page.empty(pageable);
		}
		Criteria c = Criteria.where("artisanId").is(artisanIdOf(userId)).and("paidAt").ne(null);
		if (status != null) {
			c = c.and("status").is(status);
		}
		Query q = Query.query(c);
		Query count = Query.of(q).limit(0).skip(0);
		return PageableExecutionUtils.getPage(mongo.find(q.with(pageable), Order.class), pageable,
				() -> mongo.count(count, Order.class));
	}

	public List<Order> byCheckout(String checkoutId) {
		return orders.findByCheckoutIdOrderByCreatedAtAscIdAsc(checkoutId);
	}

	// ── The client ───────────────────────────────────────────────────────────

	/** Free until it ships (D-44): everything is refunded. */
	public Order clientCancel(String userId, String id, String reason) {
		Order o = clientOrder(userId, id);
		requireStatus(o, OrderStatus.TO_SHIP);
		String why = blankToNull(reason);
		return cancelPaid(o, new Actor(userId, Role.CLIENT.name()), why == null ? "Cancelled by the client" : why, null);
	}

	// ── The artisan ──────────────────────────────────────────────────────────

	/**
	 * Books the parcel with the carrier: a label and a pick-up at the artisan's address. The
	 * parcel is computed from the products unless the artisan gives it. Already shipped: the same
	 * answer again.
	 */
	public Order ship(String userId, String id, OrderDtos.ParcelRequest parcel) {
		Order o = artisanOrder(userId, id);
		if (o.getStatus() == OrderStatus.SHIPPED && o.getShipmentId() != null) {
			return o;
		}
		requireStatus(o, OrderStatus.TO_SHIP);
		Artisan a = artisans.require(o.getArtisanId());
		Address from = a.getPickupAddress();
		if (from == null) {
			throw new AppException(ErrorCode.ORDER_NO_PICKUP_ADDRESS);
		}
		ShippingCarrier.Parcel p = parcel == null ? parcelOf(o.getItems())
				: new ShippingCarrier.Parcel(parcel.weightGrams(), parcel.lengthCm(), parcel.widthCm(), parcel.heightCm());
		Shipment s = shipments.create(o.getId(), o.getReference(), p, from, o.getShippingAddress(), contents(o));
		o.setShipmentId(s.getId());
		o.setTrackingNumber(s.getTrackingNumber());
		o.setShippedAt(clock.instant());
		try {
			return move(o, OrderStatus.SHIPPED, new Actor(userId, Role.ARTISAN.name()), null);
		}
		catch (AppException ex) {
			log.error("order {} changed while its parcel {} was booked: check the shipment", o.getReference(),
					s.getTrackingNumber());
			throw ex;
		}
	}

	/** What the parcel holds, as bought: for the commercial invoice of a parcel abroad (D-97). */
	private static List<ShippingCarrier.Item> contents(Order o) {
		return o.getItems()
			.stream()
			.map(i -> new ShippingCarrier.Item(i.name(), i.quantity(), i.unitPrice(), o.getCurrency(), i.weightGrams(),
					i.customs()))
			.toList();
	}

	/** The artisan cannot send it: the client gets everything back, the stock returns. */
	public Order artisanCancel(String userId, String id, String reason) {
		Order o = artisanOrder(userId, id);
		requireStatus(o, OrderStatus.TO_SHIP);
		return cancelPaid(o, new Actor(userId, Role.ARTISAN.name()), requireReason(reason), null);
	}

	// ── Staff ────────────────────────────────────────────────────────────────

	/** Before it ships: refunds {@code refundAmount} (null: everything left), the stock returns. */
	public Order adminCancel(String staffUserId, Role staffRole, String id, String reason, Long refundAmount) {
		Order o = require(id);
		requireStatus(o, OrderStatus.TO_SHIP);
		if (refundAmount != null && refundAmount > o.refundable()) {
			throw UserService.invalidField("refundAmount", "At most " + o.refundable() + " can be refunded");
		}
		return cancelPaid(o, new Actor(staffUserId, staffRole.name()), requireReason(reason), refundAmount);
	}

	/**
	 * A damaged or lost parcel (D-44: no returns otherwise): gives back {@code amount}, without
	 * moving the order. Allowed once the parcel left, or on a cancelled order with money left.
	 */
	public Order adminRefund(String staffUserId, String id, long amount, String reason) {
		Order o = require(id);
		if (!REFUNDABLE.contains(o.getStatus())) {
			throw invalidStatus(o);
		}
		long left = o.refundable();
		if (left == 0) {
			throw new AppException(ErrorCode.ORDER_NOT_REFUNDABLE);
		}
		if (amount > left) {
			throw UserService.invalidField("amount", "At most " + left + " can be refunded");
		}
		return refund(o, amount, requireReason(reason), staffUserId);
	}

	// ── What the payment says ────────────────────────────────────────────────

	@EventListener
	public void onPaymentCaptured(PaymentEvents.Captured event) {
		if (event.purpose() != Payment.Purpose.ORDER) {
			return;
		}
		paid(event.purposeId(), event.paymentId());
	}

	/** Paid: every order of the checkout goes to the artisans. Paid too late: refunded at once. */
	void paid(String checkoutId, String paymentId) {
		List<Order> all = byCheckout(checkoutId);
		Instant now = clock.instant();
		Map<String, Integer> ordered = new LinkedHashMap<>();
		boolean anyPaid = false;
		for (Order o : all) {
			if (o.getStatus() == OrderStatus.AWAITING_PAYMENT) {
				o.setPaymentId(paymentId);
				o.setPaymentStatus(OrderPaymentStatus.PAID);
				o.setPaidAt(now);
				o.setShipBy(now.plus(Duration.ofDays(properties.shipDays())));
				move(o, OrderStatus.TO_SHIP, Actor.JOB, null);
				o.getItems().forEach(i -> ordered.merge(i.productId(), i.quantity(), Integer::sum));
				anyPaid = true;
			}
			else if (o.getPaidAt() != null) {
				anyPaid = true;
			}
		}
		if (!anyPaid && !all.isEmpty()) {
			log.warn("checkout {} was paid after it was cancelled: refunding it", checkoutId);
			payments.release(paymentId, null, "Paid after the checkout was cancelled");
		}
		if (!ordered.isEmpty()) {
			try {
				carts.removeOrdered(all.getFirst().getClientId(), ordered);
			}
			catch (RuntimeException ex) {
				log.warn("could not take checkout {} out of the cart: {}", checkoutId, ex.toString());
			}
		}
	}

	@EventListener
	public void onPaymentFailed(PaymentEvents.Failed event) {
		if (event.purpose() != Payment.Purpose.ORDER) {
			return;
		}
		OrderPaymentStatus ps = event.status() == PaymentStatus.FAILED ? OrderPaymentStatus.FAILED
				: OrderPaymentStatus.CANCELLED;
		for (Order o : byCheckout(event.purposeId())) {
			if (o.getStatus() == OrderStatus.AWAITING_PAYMENT) {
				cancelUnpaid(o, ps, event.reason() == null ? "The payment failed" : event.reason());
			}
		}
	}

	/**
	 * A refund made in the payment provider's dashboard: recorded on the order when the checkout
	 * has only one; otherwise the team must say which order it was for.
	 */
	@EventListener
	public void onPaymentRefunded(PaymentEvents.Refunded event) {
		if (event.purpose() != Payment.Purpose.ORDER || !event.atProvider()) {
			return;
		}
		List<Order> all = byCheckout(event.purposeId());
		if (all.size() != 1) {
			log.error("refund {} of checkout {} ({} orders) was made in the provider's dashboard: record it on the "
					+ "right order by hand", event.refundId(), event.purposeId(), all.size());
			return;
		}
		Order o = all.getFirst();
		long amount = Math.min(event.amount(), Math.max(0, o.getTotal() - o.getRefundedAmount()));
		if (amount > 0) {
			recordRefund(o, amount, "Refunded in the payment provider's dashboard", null, true, false);
		}
	}

	// ── What the carrier says ────────────────────────────────────────────────

	@EventListener
	public void onShipmentStatus(ShippingEvents.StatusChanged event) {
		Order o = find(event.orderId()).orElse(null);
		if (o == null) {
			return;
		}
		OrderStatus to = switch (event.to()) {
			case DELIVERED -> o.getStatus() == OrderStatus.SHIPPED || o.getStatus() == OrderStatus.DELIVERY_FAILED
					? OrderStatus.DELIVERED : null;
			case EXCEPTION -> o.getStatus() == OrderStatus.SHIPPED ? OrderStatus.DELIVERY_FAILED : null;
			case RETURNED -> o.getStatus() == OrderStatus.SHIPPED || o.getStatus() == OrderStatus.DELIVERY_FAILED
					? OrderStatus.RETURNED : null;
			default -> null;
		};
		if (to == null) {
			return;
		}
		if (to == OrderStatus.DELIVERED) {
			o.setDeliveredAt(event.at());
		}
		move(o, to, Actor.JOB, null);
	}

	// ── Jobs (ADR-002 D-10) ──────────────────────────────────────────────────

	/** Not paid within {@code CHECKOUT_EXPIRY_MINUTES}: the payment is cancelled, the stock returns. */
	public int expireUnpaid(Instant now) {
		Query q = Query.query(Criteria.where("status").is(OrderStatus.AWAITING_PAYMENT).and("paymentDueBy").lte(now))
			.limit(JOB_BATCH);
		q.fields().include("checkoutId");
		Set<String> checkouts = new LinkedHashSet<>();
		mongo.find(q, Order.class).forEach(o -> checkouts.add(o.getCheckoutId()));
		int done = 0;
		for (String checkoutId : checkouts) {
			try {
				done += expireCheckout(checkoutId);
			}
			catch (RuntimeException ex) {
				// The payment provider is down, or the client is paying right now: the next run retries.
				log.warn("checkout job skipped {}: {}", checkoutId, ex.toString());
				JobRuns.itemFailed(checkoutId, ex);
			}
		}
		return done;
	}

	private int expireCheckout(String checkoutId) {
		Payment p = payments.findByPurpose(Payment.Purpose.ORDER, checkoutId).orElse(null);
		if (p != null && p.getStatus().isCharged()) {
			paid(checkoutId, p.getId()); // Its event was missed.
			return 0;
		}
		if (p != null && p.getStatus() == PaymentStatus.REQUIRES_PAYMENT) {
			payments.release(p.getId(), null, "Not paid in time");
		}
		int done = 0;
		for (Order o : byCheckout(checkoutId)) {
			if (o.getStatus() == OrderStatus.AWAITING_PAYMENT) {
				cancelUnpaid(o, OrderPaymentStatus.CANCELLED, "Not paid in time");
				done++;
			}
		}
		return done;
	}

	/** Paid and not shipped by {@code shipBy}: cancelled, everything refunded. */
	public int cancelUnshipped(Instant now) {
		return sweep(Query.query(Criteria.where("status").is(OrderStatus.TO_SHIP).and("shipBy").lte(now)),
				o -> cancelPaid(o, Actor.JOB, "Not shipped in time", null));
	}

	/** Not shipped, and its deadline is near: the artisan is reminded, once (D-90). */
	public int remindToShip(Instant now) {
		List<Order> due = mongo
			.find(Query.query(Criteria.where("status").is(OrderStatus.TO_SHIP)
				.and("shipBy").gt(now).lte(now.plus(SHIP_REMINDER))).with(Sort.by("shipBy")), Order.class)
			.stream()
			.filter(o -> !now.isBefore(Reminders.timeBefore(o.getShipBy(), SHIP_REMINDER, o.getPaidAt())))
			.toList();
		return reminders.send(due, now, o -> "order-ship:" + o.getId(), o -> find(o.getId())
			.filter(current -> current.getStatus() == OrderStatus.TO_SHIP)
			.map(OrderEvents.ShipDue::new));
	}

	private int sweep(Query query, Consumer<Order> action) {
		int done = 0;
		for (Order o : mongo.find(query.limit(JOB_BATCH), Order.class)) {
			try {
				action.accept(o);
				done++;
			}
			catch (RuntimeException ex) {
				log.warn("order job skipped {}: {}", o.getReference(), ex.toString());
				JobRuns.itemFailed(o.getReference(), ex);
			}
		}
		return done;
	}

	// ── A closed client account (D-38) ───────────────────────────────────────

	/**
	 * The client's name, phone and street go from the orders that are done. An order still on
	 * its way keeps them until it is done (the carrier needs them), then loses them.
	 */
	@EventListener
	public void onAccountEnabledChanged(AccountEnabledChanged event) {
		if (event.enabled() || event.role() != Role.CLIENT
				|| users.findById(event.userId()).map(User::getStatus).orElse(null) != UserStatus.CLOSED) {
			return;
		}
		mongo.updateMulti(Query.query(Criteria.where("clientUserId").is(event.userId()).and("status").in(FINAL)
			.and("addressRemoved").is(false)), removeAddress(), Order.class);
	}

	private void removeAddressIfClosed(Order o) {
		if (!FINAL.contains(o.getStatus()) || o.isAddressRemoved()) {
			return;
		}
		if (users.findById(o.getClientUserId()).map(User::getStatus).orElse(null) == UserStatus.CLOSED) {
			mongo.updateFirst(Query.query(Criteria.where("_id").is(new ObjectId(o.getId()))), removeAddress(),
					Order.class);
		}
	}

	private static Update removeAddress() {
		return new Update().set("shippingAddress.fullName", null).set("shippingAddress.phone", null)
			.set("shippingAddress.line1", null).set("shippingAddress.line2", null).set("addressRemoved", true)
			.inc("version", 1);
	}

	// ── Used by reviews and messaging ────────────────────────────────────────

	public record DeliveredFrom(String artisanId, Instant lastDeliveredAt) {
	}

	/** Whether this client received an order from this artisan: who may review them (3.13). */
	public boolean hasDelivered(String clientId, String artisanId) {
		return mongo.exists(Query.query(Criteria.where("clientId").is(clientId).and("artisanId").is(artisanId)
			.and("status").is(OrderStatus.DELIVERED)), Order.class);
	}

	/** Whether this client received an order, from anyone. */
	public boolean hasDelivered(String clientId) {
		return mongo.exists(Query.query(Criteria.where("clientId").is(clientId)
			.and("status").is(OrderStatus.DELIVERED)), Order.class);
	}

	/** Whether this client paid an order from this artisan: who the artisan may write to first. */
	public boolean hasOrdered(String clientId, String artisanId) {
		return mongo.exists(Query.query(Criteria.where("clientId").is(clientId).and("artisanId").is(artisanId)
			.and("paidAt").ne(null)), Order.class);
	}

	/** The artisans this client received an order from, the most recent first. */
	public List<DeliveredFrom> deliveredFrom(String clientId) {
		Query q = Query.query(Criteria.where("clientId").is(clientId).and("status").is(OrderStatus.DELIVERED))
			.with(Sort.by(Sort.Direction.DESC, "deliveredAt"))
			.limit(500);
		q.fields().include("artisanId", "deliveredAt");
		Map<String, DeliveredFrom> byArtisan = new LinkedHashMap<>();
		for (Order o : mongo.find(q, Order.class)) {
			byArtisan.putIfAbsent(o.getArtisanId(), new DeliveredFrom(o.getArtisanId(), o.getDeliveredAt()));
		}
		return List.copyOf(byArtisan.values());
	}

	/**
	 * Orders delivered after {@code from} and until {@code to}: whose clients may be invited to review (P2.6).
	 * No limit: those already invited are left out later, and a limit would hide the others behind them.
	 */
	public List<Order> deliveredBetween(Instant from, Instant to) {
		return mongo.find(Query.query(Criteria.where("status").is(OrderStatus.DELIVERED).and("deliveredAt").gt(from).lte(to))
			.with(Sort.by("deliveredAt")), Order.class);
	}

	/** Orders delivered since then (the earnings catch-up), at most 500, oldest first. */
	public List<Order> deliveredSince(Instant since) {
		return mongo.find(Query.query(Criteria.where("status").is(OrderStatus.DELIVERED).and("deliveredAt").gte(since))
			.with(Sort.by("deliveredAt")).limit(500), Order.class);
	}

	// ── Used by CheckoutService ──────────────────────────────────────────────

	/** The checkout's payment could not start: its orders never were, the stock returns. */
	void discardUnpaid(Collection<Order> created) {
		for (Order o : created) {
			try {
				o.getItems().forEach(i -> products.returnStock(i.productId(), i.quantity()));
				orders.deleteById(o.getId());
			}
			catch (RuntimeException ex) {
				log.error("could not discard order {} after its payment failed to start: {}", o.getReference(),
						ex.toString());
			}
		}
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	/** Weights summed; the boxes side by side on their largest faces, stacked in height. */
	static ShippingCarrier.Parcel parcelOf(List<Order.Item> items) {
		int weight = 0;
		int length = 1;
		int width = 1;
		int height = 0;
		for (Order.Item i : items) {
			weight += i.weightGrams() * i.quantity();
			length = Math.max(length, i.lengthCm());
			width = Math.max(width, i.widthCm());
			height += i.heightCm() * i.quantity();
		}
		return new ShippingCarrier.Parcel(Math.max(weight, 1), length, width, Math.max(height, 1));
	}

	private void cancelUnpaid(Order o, OrderPaymentStatus paymentStatus, String reason) {
		o.setPaymentStatus(paymentStatus);
		o.setCancellationReason(reason);
		o.setCancelledBy(SYSTEM);
		move(o, OrderStatus.CANCELLED, Actor.JOB, reason);
		returnStock(o);
	}

	/** Cancels a paid order: the move, then the refund (undone if the refund fails), then the stock. */
	private Order cancelPaid(Order o, Actor by, String reason, Long refundAmount) {
		OrderStatus from = o.getStatus();
		long amount = refundAmount == null ? o.refundable() : Math.min(refundAmount, o.refundable());
		o.setCancellationReason(reason);
		o.setCancelledBy(by.role());
		Order moved = write(o, OrderStatus.CANCELLED, by, reason, new OrderEvents.Cancelling(o, amount));
		long refunded;
		try {
			refunded = amount > 0 ? payments.release(moved.getPaymentId(), amount, reason) : 0;
		}
		catch (RuntimeException ex) {
			undo(moved, from);
			throw ex;
		}
		events.publishEvent(new OrderEvents.Moved(moved, from));
		returnStock(moved);
		Order out = refunded > 0 ? recordRefund(moved, refunded, reason, by.userId(), false, true) : moved;
		removeAddressIfClosed(out);
		return out;
	}

	private Order refund(Order o, long amount, String reason, String byUserId) {
		long refunded = payments.release(o.getPaymentId(), amount, reason);
		return refunded > 0 ? recordRefund(o, refunded, reason, byUserId, false, false) : o;
	}

	private Order recordRefund(Order o, long amount, String reason, String byUserId, boolean atProvider,
			boolean cancellation) {
		for (int attempt = 0;; attempt++) {
			List<Order.Refund> refunds = new ArrayList<>(o.getRefunds());
			refunds.add(new Order.Refund(amount, reason, clock.instant(), byUserId, atProvider));
			o.setRefunds(refunds);
			o.setRefundedAmount(o.getRefundedAmount() + amount);
			o.setPaymentStatus(o.getRefundedAmount() >= o.getTotal() ? OrderPaymentStatus.REFUNDED
					: OrderPaymentStatus.PARTIALLY_REFUNDED);
			try {
				Order refunded = o;
				return transactions.write(() -> {
					Order saved = orders.save(refunded);
					events.publishEvent(new OrderEvents.Refunded(saved, amount, saved.getRefundedAmount(), atProvider,
							cancellation));
					return saved;
				});
			}
			catch (OptimisticLockingFailureException ex) {
				if (attempt == 2) {
					// The money went back: this must not be lost.
					log.error("refund of {} on order {} was made but could not be recorded: {}", amount, o.getReference(),
							ex.toString());
					throw new AppException(ErrorCode.CONFLICT, "The order changed meanwhile: reload it");
				}
				o = require(o.getId());
			}
		}
	}

	private void returnStock(Order o) {
		for (Order.Item i : o.getItems()) {
			try {
				products.returnStock(i.productId(), i.quantity());
			}
			catch (RuntimeException ex) {
				log.error("could not return {} of product {} (order {}): {}", i.quantity(), i.productId(),
						o.getReference(), ex.toString());
			}
		}
	}

	/** Writes the move and tells the rest of the app (notifications, mails, earnings). */
	private Order move(Order o, OrderStatus to, Actor by, String reason) {
		Order saved = write(o, to, by, reason, new OrderEvents.Moved(o, o.getStatus()));
		removeAddressIfClosed(saved);
		return saved;
	}

	private Order write(Order o, OrderStatus to, Actor by, String reason, Object event) {
		List<Order.StatusChange> history = new ArrayList<>(o.getStatusHistory());
		history.add(new Order.StatusChange(o.getStatus(), to, clock.instant(), by.userId(), by.role(), reason));
		o.setStatusHistory(history);
		o.setStatus(to);
		return save(o, event);
	}

	private void undo(Order moved, OrderStatus from) {
		try {
			List<Order.StatusChange> history = new ArrayList<>(moved.getStatusHistory());
			history.removeLast();
			moved.setStatusHistory(history);
			moved.setStatus(from);
			moved.setCancellationReason(null);
			moved.setCancelledBy(null);
			save(moved, new OrderEvents.CancellationUndone(moved));
		}
		catch (RuntimeException ex) {
			log.error("could not undo the cancellation of {} after a payment failure: {}", moved.getReference(),
					ex.toString());
		}
	}

	/** Saves the order and tells {@code event} in the same transaction. */
	private Order save(Order o, Object event) {
		try {
			return transactions.write(() -> {
				Order saved = orders.save(o);
				events.publishEvent(event);
				return saved;
			});
		}
		catch (OptimisticLockingFailureException ex) {
			throw new AppException(ErrorCode.CONFLICT, "The order changed meanwhile: reload it and try again");
		}
	}

	private static void requireStatus(Order o, OrderStatus expected) {
		if (o.getStatus() != expected) {
			throw invalidStatus(o);
		}
	}

	private static AppException invalidStatus(Order o) {
		return new AppException(ErrorCode.ORDER_INVALID_STATUS, "The order is " + o.getStatus() + ": it cannot do this now");
	}

	private static String requireReason(String reason) {
		String why = blankToNull(reason);
		if (why == null) {
			throw UserService.invalidField("reason", "Say why: the client reads it");
		}
		return why;
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}

	private static AppException notFound() {
		return new AppException(ErrorCode.NOT_FOUND, "Order not found");
	}
}
