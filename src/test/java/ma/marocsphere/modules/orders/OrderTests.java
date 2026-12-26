package ma.marocsphere.modules.orders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.Address;
import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.repositories.ArtisanRepository;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.models.SaleOption;
import ma.marocsphere.modules.catalog.repositories.ProductRepository;
import ma.marocsphere.modules.clients.models.Client;
import ma.marocsphere.modules.clients.repositories.ClientRepository;
import ma.marocsphere.modules.notifications.models.Notification;
import ma.marocsphere.modules.notifications.models.NotificationKind;
import ma.marocsphere.modules.orders.models.CheckoutQuote;
import ma.marocsphere.modules.orders.models.Order;
import ma.marocsphere.modules.orders.models.OrderPaymentStatus;
import ma.marocsphere.modules.orders.models.OrderStatus;
import ma.marocsphere.modules.orders.services.OrderService;
import ma.marocsphere.modules.payments.models.Payment;
import ma.marocsphere.modules.payments.models.PaymentStatus;
import ma.marocsphere.modules.payments.services.PaymentService;
import ma.marocsphere.modules.payouts.models.Earning;
import ma.marocsphere.modules.payouts.models.EarningStatus;
import ma.marocsphere.modules.shipping.models.Shipment;
import ma.marocsphere.modules.shipping.services.ShipmentService;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

/** Checkout, orders, shipping and order earnings (3.13, D-68). */
class OrderTests extends ApiTest {

	static final String CART = "/api/client/cart";
	static final String CHECKOUT = "/api/client/checkout";
	static final String CLIENT_ORDERS = "/api/client/orders";
	static final String ARTISAN_ORDERS = "/api/artisan/orders";

	@Autowired
	ArtisanRepository artisans;

	@Autowired
	ProductRepository products;

	@Autowired
	ClientRepository clients;

	@Autowired
	OrderService orders;

	@Autowired
	ShipmentService shipments;

	@Autowired
	PaymentService payments;

	User potter;

	User tanner;

	User client;

	String potterId;

	String tannerId;

	String clientId;

	String tajine;

	String bag;

	String home;

	String paris;

	@BeforeEach
	void aShop() {
		potter = user(Role.ARTISAN);
		tanner = user(Role.ARTISAN);
		potterId = artisan(potter, false, pickup("Safi"));
		tannerId = artisan(tanner, true, pickup("Fès"));
		tajine = product(potterId, "Tajine", 35_000, 5);
		bag = product(tannerId, "Bag", 120_000, 2);
		client = user(Role.CLIENT);
		Client c = new Client(client.getId());
		home = new ObjectId().toHexString();
		paris = new ObjectId().toHexString();
		c.setAddresses(List.of(
				new Address(home, "Amina Test", "+212600000000", "1 rue Test", null, "Casablanca", "20000", "MA", true),
				new Address(paris, "Amina Test", "+33600000000", "2 rue Essai", null, "Paris", "75001", "FR", false)));
		clientId = clients.save(c).getId();
	}

	String artisan(User u, boolean exports, Address pickup) {
		Artisan a = new Artisan(u.getId(), "POTTERY", pickup == null ? "Safi" : pickup.city(), null, exports);
		a.setPickupAddress(pickup);
		return artisans.save(a).getId();
	}

	static Address pickup(String city) {
		return new Address(null, "Atelier", "+212500000000", "Medina", null, city, "46000", "MA", null);
	}

	String product(String artisanId, String name, long price, int stock) {
		Product p = new Product(artisanId);
		p.setName(name);
		p.setStatus(PublicationStatus.PUBLISHED);
		p.setSale(new SaleOption(true, price, "MAD", stock, 1_000, 20, 20, 10));
		return products.save(p).getId();
	}

	int stock(String productId) {
		return products.findById(productId).orElseThrow().getSale().stock();
	}

	void add(User who, String productId, int quantity) throws Exception {
		putAs(who, CART + "/items/" + productId, "{\"quantity\":" + quantity + "}").andExpect(status().isOk());
	}

	String quote(User who, String addressId) throws Exception {
		return read(postAs(who, CHECKOUT + "/quote", "{\"addressId\":\"" + addressId + "\"}").andExpect(status().isOk()),
				"$.data.quoteId");
	}

	record Checkout(String id, String secret) {
	}

	Checkout checkout(User who, String quoteId) throws Exception {
		var result = postAs(who, CHECKOUT, "{\"quoteId\":\"" + quoteId + "\"}").andExpect(status().isCreated());
		return new Checkout(read(result, "$.data.checkoutId"), read(result, "$.data.payment.clientSecret"));
	}

	void pay(String secret, String result) throws Exception {
		mvc.perform(withJson(post("/api/public/fake-payments/confirm"),
				"{\"clientSecret\":\"" + secret + "\",\"result\":\"" + result + "\"}"))
			.andExpect(status().isOk());
	}

	/** Tajine × 2 (potter) and bag × 1 (tanner), checked out to Casablanca and paid. */
	List<Order> paidOrders() throws Exception {
		add(client, tajine, 2);
		add(client, bag, 1);
		Checkout c = checkout(client, quote(client, home));
		pay(c.secret(), "SUCCEEDED");
		return orders.byCheckout(c.id());
	}

	Order potterOrder(List<Order> list) {
		return list.stream().filter(o -> o.getArtisanId().equals(potterId)).findFirst().orElseThrow();
	}

	List<NotificationKind> kinds(User u) {
		return mongo.find(Query.query(Criteria.where("userId").is(u.getId())), Notification.class)
			.stream()
			.map(Notification::getKind)
			.toList();
	}

	/** Makes the fake parcel's story start {@code ago} back, ending as {@code end} (D, E or R). */
	void age(Order o, Duration ago, char end) {
		Shipment s = shipments.findByOrderId(o.getId()).orElseThrow();
		String tracking = "FAKE-" + Instant.now().minus(ago).getEpochSecond() + "-" + end + "TEST" + end + end;
		mongo.updateFirst(Query.query(Criteria.where("_id").is(new ObjectId(s.getId()))),
				new Update().set("trackingNumber", tracking), Shipment.class);
	}

	Order ship(Order o) throws Exception {
		postAs(potter, ARTISAN_ORDERS + "/" + o.getId() + "/ship", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("SHIPPED"))
			.andExpect(jsonPath("$.data.tracking.trackingNumber").value(startsWith("FAKE-")));
		return orders.require(o.getId());
	}

	Order deliver(Order o) {
		age(o, Duration.ofHours(3), 'D');
		shipments.refreshMoving();
		return orders.require(o.getId());
	}

	// ── A product staff hide (P1.9) ──────────────────────────────────────────

	@Test
	void hidingAProductStopsNewCheckoutsNotAPaymentAlreadyStarted() throws Exception {
		User other = user(Role.CLIENT);
		Client c = new Client(other.getId());
		String address = new ObjectId().toHexString();
		c.setAddresses(List.of(new Address(address, "Other", "+212600000001", "3 rue Test", null, "Rabat", "10000", "MA", true)));
		clients.save(c);
		add(client, tajine, 1);
		add(other, tajine, 1);
		Checkout started = checkout(client, quote(client, home));
		String quoted = quote(other, address);

		postAs(user(Role.ADMIN), "/api/admin/products/" + tajine + "/hide", "{\"reason\":\"Contrefaçon\"}")
			.andExpect(status().isOk());

		postAs(other, CHECKOUT, "{\"quoteId\":\"" + quoted + "\"}").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CHECKOUT_QUOTE_STALE"));
		postAs(other, CHECKOUT + "/quote", "{\"addressId\":\"" + address + "\"}").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CHECKOUT_CART_NOT_READY"));
		pay(started.secret(), "SUCCEEDED");
		Order order = potterOrder(orders.byCheckout(started.id()));
		assertThat(order.getStatus()).isEqualTo(OrderStatus.TO_SHIP);
		assertThat(ship(order).getStatus()).isEqualTo(OrderStatus.SHIPPED);
	}

	// ── Quote ────────────────────────────────────────────────────────────────

	@Test
	void aQuoteHasOneGroupPerArtisanWithItsShipping() throws Exception {
		add(client, tajine, 2);
		add(client, bag, 1);
		postAs(client, CHECKOUT + "/quote", "{\"addressId\":\"" + home + "\"}").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.quoteId").isNotEmpty())
			.andExpect(jsonPath("$.data.groups", hasSize(2)))
			.andExpect(jsonPath("$.data.groups[0].artisan.id").value(potterId))
			// 2 kg real (20 × 20 × 20 is only 1.6 kg by volume): 35 MAD + 10 MAD.
			.andExpect(jsonPath("$.data.groups[0].shippingFee").value(4_500))
			.andExpect(jsonPath("$.data.groups[0].service").value("DOMESTIC"))
			.andExpect(jsonPath("$.data.groups[1].shippingFee").value(3_500))
			.andExpect(jsonPath("$.data.itemsTotal").value(190_000))
			.andExpect(jsonPath("$.data.total").value(198_000))
			.andExpect(jsonPath("$.data.shippable").value(true));
	}

	@Test
	void abroadNeedsAnArtisanWhoExportsAndThenTheClientPaysDuties() throws Exception {
		add(client, tajine, 1);
		add(client, bag, 1);
		postAs(client, CHECKOUT + "/quote", "{\"addressId\":\"" + paris + "\"}").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.quoteId").doesNotExist())
			.andExpect(jsonPath("$.data.shippable").value(false))
			.andExpect(jsonPath("$.data.groups[0].problem").value("NO_EXPORT"))
			.andExpect(jsonPath("$.data.groups[1].problem").doesNotExist())
			.andExpect(jsonPath("$.data.groups[1].shippingFee").value(25_000))
			.andExpect(jsonPath("$.data.groups[1].service").value("EXPRESS_WORLDWIDE"))
			.andExpect(jsonPath("$.data.groups[1].dutiesPaidByRecipient").value(true));
		assertThat(mongo.count(new Query(), CheckoutQuote.class)).as("nothing to check out").isZero();
	}

	@Test
	void anArtisanWithoutAPickupAddressCannotBeCheckedOut() throws Exception {
		User u = user(Role.ARTISAN);
		String noPickup = product(artisan(u, true, null), "Vase", 10_000, 1);
		add(client, noPickup, 1);
		postAs(client, CHECKOUT + "/quote", "{\"addressId\":\"" + home + "\"}").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.groups[0].problem").value("NO_PICKUP_ADDRESS"))
			.andExpect(jsonPath("$.data.quoteId").doesNotExist());
	}

	@Test
	void aCartThatIsNotReadyOrAnAddressNotTheirsIsRefused() throws Exception {
		postAs(client, CHECKOUT + "/quote", "{\"addressId\":\"" + home + "\"}").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CHECKOUT_CART_NOT_READY"));
		add(client, tajine, 1);
		postAs(client, CHECKOUT + "/quote", "{\"addressId\":\"" + new ObjectId() + "\"}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.addressId").exists());
	}

	// ── Checkout and payment ─────────────────────────────────────────────────

	@Test
	void checkoutTakesTheStockAndPayingSendsTheOrdersToTheArtisans() throws Exception {
		add(client, tajine, 2);
		add(client, bag, 1);
		String quoteId = quote(client, home);
		var created = postAs(client, CHECKOUT, "{\"quoteId\":\"" + quoteId + "\"}").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.orders", hasSize(2)))
			.andExpect(jsonPath("$.data.orders[0].status").value("AWAITING_PAYMENT"))
			.andExpect(jsonPath("$.data.orders[0].reference").value(startsWith("MS-O-")))
			.andExpect(jsonPath("$.data.total").value(198_000))
			.andExpect(jsonPath("$.data.payment.provider").value("fake"))
			.andExpect(jsonPath("$.data.payment.status").value("REQUIRES_PAYMENT"))
			.andExpect(jsonPath("$.data.payment.clientSecret").isNotEmpty());
		String checkoutId = read(created, "$.data.checkoutId");
		String secret = read(created, "$.data.payment.clientSecret");
		assertThat(stock(tajine)).isEqualTo(3);
		assertThat(stock(bag)).isEqualTo(1);
		Payment p = payments.findByPurpose(Payment.Purpose.ORDER, checkoutId).orElseThrow();
		assertThat(p.getCaptureMethod()).isEqualTo("AUTOMATIC");
		assertThat(p.getAmount()).isEqualTo(198_000);

		postAs(client, CHECKOUT, "{\"quoteId\":\"" + quoteId + "\"}").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.checkoutId").value(checkoutId));
		assertThat(mongo.count(new Query(), Order.class)).as("the same quote twice is one checkout").isEqualTo(2);
		getAs(potter, ARTISAN_ORDERS).andExpect(jsonPath("$.data", hasSize(0)));

		pay(secret, "SUCCEEDED");
		List<Order> paid = orders.byCheckout(checkoutId);
		assertThat(paid).extracting(Order::getStatus).containsOnly(OrderStatus.TO_SHIP);
		assertThat(paid).extracting(Order::getPaymentStatus).containsOnly(OrderPaymentStatus.PAID);
		assertThat(paid.getFirst().getShipBy()).isAfter(Instant.now().plus(Duration.ofDays(4)));
		assertThat(payments.require(p.getId()).getStatus()).isEqualTo(PaymentStatus.CAPTURED);
		getAs(client, CART).andExpect(jsonPath("$.data.lineCount").value(0));
		getAs(potter, ARTISAN_ORDERS).andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].items[0].quantity").value(2))
			.andExpect(jsonPath("$.data[0].client.userId").value(client.getId()))
			.andExpect(jsonPath("$.data[0].client.id").value(clientId));
		getAs(client, CLIENT_ORDERS).andExpect(jsonPath("$.data", hasSize(2)))
			.andExpect(jsonPath("$.data[0].clientSecret").doesNotExist());
		assertThat(kinds(potter)).containsExactly(NotificationKind.PROVIDER_ORDER_TO_SHIP);
		assertThat(kinds(client)).contains(NotificationKind.CLIENT_ORDER_PAID);
	}

	@Test
	void aChangedCartOrPriceOrAnOldQuoteIsRefused() throws Exception {
		add(client, tajine, 1);
		String quoteId = quote(client, home);
		add(client, tajine, 2);
		postAs(client, CHECKOUT, "{\"quoteId\":\"" + quoteId + "\"}").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CHECKOUT_QUOTE_STALE"));

		quoteId = quote(client, home);
		Product p = products.findById(tajine).orElseThrow();
		p.setSale(new SaleOption(true, 40_000L, "MAD", 5, 1_000, 20, 20, 10));
		products.save(p);
		postAs(client, CHECKOUT, "{\"quoteId\":\"" + quoteId + "\"}").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CHECKOUT_QUOTE_STALE"));

		quoteId = quote(client, home);
		mongo.updateFirst(Query.query(Criteria.where("_id").is(new ObjectId(quoteId))),
				new Update().set("expiresAt", Instant.now().minusSeconds(1)), CheckoutQuote.class);
		postAs(client, CHECKOUT, "{\"quoteId\":\"" + quoteId + "\"}").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CHECKOUT_QUOTE_EXPIRED"));
		assertThat(mongo.count(new Query(), Order.class)).isZero();
	}

	@Test
	void twoClientsCannotBothBuyTheLastOne() throws Exception {
		User other = user(Role.CLIENT);
		Client c = new Client(other.getId());
		String otherHome = new ObjectId().toHexString();
		c.setAddresses(List.of(new Address(otherHome, "Other", "+212611111111", "3 rue", null, "Rabat", "10000", "MA",
				true)));
		clients.save(c);
		add(client, bag, 2);
		add(other, bag, 2);
		String mine = quote(client, home);
		String theirs = quote(other, otherHome);
		checkout(client, mine);
		postAs(other, CHECKOUT, "{\"quoteId\":\"" + theirs + "\"}").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CART_NOT_ENOUGH_STOCK"))
			.andExpect(jsonPath("$.error.details.productId").value(bag));
		assertThat(stock(bag)).isZero();
		assertThat(mongo.count(new Query(), Order.class)).isEqualTo(1);
		assertThat(mongo.findById(theirs, CheckoutQuote.class).getUsedAt()).as("their quote is still unused").isNull();
	}

	@Test
	void aDeclinedCardCancelsTheCheckoutAndReturnsTheStock() throws Exception {
		add(client, tajine, 2);
		Checkout c = checkout(client, quote(client, home));
		pay(c.secret(), "FAILED");
		Order o = orders.byCheckout(c.id()).getFirst();
		assertThat(o.getStatus()).isEqualTo(OrderStatus.CANCELLED);
		assertThat(o.getPaymentStatus()).isEqualTo(OrderPaymentStatus.FAILED);
		assertThat(stock(tajine)).isEqualTo(5);
		getAs(client, CART).andExpect(jsonPath("$.data.lineCount").value(1));
		assertThat(kinds(potter)).as("an unpaid checkout tells the artisan nothing").isEmpty();
	}

	@Test
	void anUnpaidCheckoutLapses() throws Exception {
		add(client, tajine, 1);
		Checkout c = checkout(client, quote(client, home));
		mongo.updateMulti(Query.query(Criteria.where("checkoutId").is(new ObjectId(c.id()))),
				new Update().set("paymentDueBy", Instant.now().minusSeconds(1)), Order.class);
		assertThat(orders.expireUnpaid(Instant.now())).isEqualTo(1);
		Order o = orders.byCheckout(c.id()).getFirst();
		assertThat(o.getStatus()).isEqualTo(OrderStatus.CANCELLED);
		assertThat(o.getPaymentStatus()).isEqualTo(OrderPaymentStatus.CANCELLED);
		assertThat(stock(tajine)).isEqualTo(5);
		assertThat(payments.findByPurpose(Payment.Purpose.ORDER, c.id()).orElseThrow().getStatus())
			.isEqualTo(PaymentStatus.CANCELLED);
	}

	// ── Shipping, delivery, earnings ─────────────────────────────────────────

	@Test
	void theArtisanShipsPrintsTheLabelAndDeliveryEarnsThem() throws Exception {
		Order o = potterOrder(paidOrders());
		getAs(tanner, ARTISAN_ORDERS + "/" + o.getId()).andExpect(status().isNotFound());
		getAs(potter, ARTISAN_ORDERS + "/" + o.getId() + "/label").andExpect(status().isNotFound());
		o = ship(o);
		postAs(potter, ARTISAN_ORDERS + "/" + o.getId() + "/ship", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.tracking.trackingNumber").value(o.getTrackingNumber()));
		assertThat(mongo.count(new Query(), Shipment.class)).as("shipping twice books one parcel").isEqualTo(1);
		getAs(potter, ARTISAN_ORDERS + "/" + o.getId() + "/label").andExpect(status().isOk())
			.andExpect(header().string("Content-Type", "application/pdf"))
			.andExpect(content().string(startsWith("%PDF-")));
		getAs(tanner, ARTISAN_ORDERS + "/" + o.getId() + "/label").andExpect(status().isNotFound());
		assertThat(kinds(client)).contains(NotificationKind.CLIENT_ORDER_SHIPPED);

		o = deliver(o);
		assertThat(o.getStatus()).isEqualTo(OrderStatus.DELIVERED);
		assertThat(o.getDeliveredAt()).isNotNull();
		Earning e = mongo.findOne(Query.query(Criteria.where("source.type").is("ORDER").and("source.id")
			.is(o.getId())), Earning.class);
		assertThat(e).isNotNull();
		assertThat(e.getGross()).as("the items, not the shipping").isEqualTo(70_000);
		assertThat(e.getCommission()).isEqualTo(3_500);
		assertThat(e.getStatus()).isEqualTo(EarningStatus.HELD);
		assertThat(e.getBeneficiaryId()).isEqualTo(potterId);

		getAs(client, "/api/client/reviews/to-write").andExpect(jsonPath("$.data[0].target.id").value(potterId));
		postAs(client, "/api/client/reviews",
				"{\"targetType\":\"ARTISAN\",\"targetId\":\"" + potterId + "\",\"rating\":5}")
			.andExpect(status().isCreated());
		postAs(client, "/api/client/reviews",
				"{\"targetType\":\"ARTISAN\",\"targetId\":\"" + tannerId + "\",\"rating\":5}")
			.andExpect(status().isConflict());
	}

	@Test
	void aDeliveryProblemAndAReturnMoveTheOrder() throws Exception {
		List<Order> paid = paidOrders();
		Order o = ship(potterOrder(paid));
		// Steps of 30 minutes: the problem at 120, back with the artisan at 150.
		age(o, Duration.ofMinutes(130), 'R');
		shipments.refreshMoving();
		assertThat(orders.require(o.getId()).getStatus()).isEqualTo(OrderStatus.DELIVERY_FAILED);
		age(o, Duration.ofHours(4), 'R');
		shipments.refreshMoving();
		assertThat(orders.require(o.getId()).getStatus()).isEqualTo(OrderStatus.RETURNED);
		assertThat(kinds(client)).contains(NotificationKind.CLIENT_ORDER_DELIVERY_PROBLEM);
		assertThat(kinds(potter)).contains(NotificationKind.PROVIDER_ORDER_RETURNED);
	}

	// ── Cancelling and refunding ─────────────────────────────────────────────

	@Test
	void theClientCancelsFreeUntilItShips() throws Exception {
		List<Order> paid = paidOrders();
		Order mine = potterOrder(paid);
		postAs(client, CLIENT_ORDERS + "/" + mine.getId() + "/cancel", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("CANCELLED"))
			.andExpect(jsonPath("$.data.paymentStatus").value("REFUNDED"))
			.andExpect(jsonPath("$.data.refundedAmount").value(74_500));
		assertThat(stock(tajine)).isEqualTo(5);
		Payment p = payments.require(mine.getPaymentId());
		assertThat(p.getAmountRefunded()).isEqualTo(74_500);
		assertThat(p.getStatus()).as("the other order is still paid").isEqualTo(PaymentStatus.PARTIALLY_REFUNDED);
		assertThat(kinds(potter)).contains(NotificationKind.PROVIDER_ORDER_CANCELLED);
		assertThat(kinds(client)).doesNotContain(NotificationKind.CLIENT_ORDER_CANCELLED,
				NotificationKind.CLIENT_ORDER_REFUNDED);

		Order bagOrder = paid.stream().filter(o -> o.getArtisanId().equals(tannerId)).findFirst().orElseThrow();
		postAs(tanner, ARTISAN_ORDERS + "/" + bagOrder.getId() + "/ship", null).andExpect(status().isOk());
		postAs(client, CLIENT_ORDERS + "/" + bagOrder.getId() + "/cancel", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("ORDER_INVALID_STATUS"));
	}

	@Test
	void theArtisanMustSayWhyTheyCancel() throws Exception {
		Order o = potterOrder(paidOrders());
		postAs(potter, ARTISAN_ORDERS + "/" + o.getId() + "/cancel", "{}").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.reason").exists());
		postAs(potter, ARTISAN_ORDERS + "/" + o.getId() + "/cancel", "{\"reason\":\"Broken in the kiln\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.cancelledBy").value("ARTISAN"));
		assertThat(kinds(client)).contains(NotificationKind.CLIENT_ORDER_CANCELLED);
	}

	@Test
	void notShippedInTimeIsCancelledAndRefunded() throws Exception {
		Order o = potterOrder(paidOrders());
		mongo.updateFirst(Query.query(Criteria.where("_id").is(new ObjectId(o.getId()))),
				new Update().set("shipBy", Instant.now().minusSeconds(1)), Order.class);
		assertThat(orders.cancelUnshipped(Instant.now())).isEqualTo(1);
		Order after = orders.require(o.getId());
		assertThat(after.getStatus()).isEqualTo(OrderStatus.CANCELLED);
		assertThat(after.getCancelledBy()).isEqualTo("SYSTEM");
		assertThat(after.getPaymentStatus()).isEqualTo(OrderPaymentStatus.REFUNDED);
	}

	@Test
	void staffRefundAParcelAndTheArtisansEarningFollows() throws Exception {
		Order o = deliver(ship(potterOrder(paidOrders())));
		String refund = "{\"amount\":10000,\"reason\":\"Arrived broken\"}";
		postAs(user(Role.SUPPORT), "/api/admin/orders/" + o.getId() + "/refund", refund).andExpect(status().isForbidden());
		getAs(user(Role.SUPPORT), "/api/admin/orders?status=DELIVERED").andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].shippingAddress.city").value("Casablanca"));
		User admin = user(Role.ADMIN);
		postAs(admin, "/api/admin/orders/" + o.getId() + "/refund", "{\"amount\":100000,\"reason\":\"x\"}")
			.andExpect(status().isBadRequest());
		postAs(admin, "/api/admin/orders/" + o.getId() + "/refund", refund).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("DELIVERED"))
			.andExpect(jsonPath("$.data.paymentStatus").value("PARTIALLY_REFUNDED"))
			.andExpect(jsonPath("$.data.refunds", hasSize(1)));
		Earning e = mongo.findOne(Query.query(Criteria.where("source.type").is("ORDER")), Earning.class);
		assertThat(e.getGross()).isEqualTo(60_000);
		assertThat(kinds(client)).contains(NotificationKind.CLIENT_ORDER_REFUNDED);

		postAs(admin, "/api/admin/orders/" + o.getId() + "/cancel", "{\"reason\":\"x\"}").andExpect(status().isConflict());
		postAs(admin, "/api/admin/shipments/" + o.getShipmentId() + "/refresh", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("DELIVERED"));
	}

	@Test
	void aRefundInTheProvidersDashboardLandsOnTheOnlyOrder() throws Exception {
		add(client, tajine, 1);
		Checkout c = checkout(client, quote(client, home));
		pay(c.secret(), "SUCCEEDED");
		Payment p = payments.findByPurpose(Payment.Purpose.ORDER, c.id()).orElseThrow();
		payments.refundedAtProvider(p.getProviderIntentId(), 5_000, "re_dashboard");
		Order o = orders.byCheckout(c.id()).getFirst();
		assertThat(o.getRefundedAmount()).isEqualTo(5_000);
		assertThat(o.getRefunds()).singleElement().satisfies(r -> assertThat(r.atProvider()).isTrue());
	}

	// ── Messaging, closing ───────────────────────────────────────────────────

	@Test
	void anArtisanMayWriteFirstToAClientWhoOrderedFromThem() throws Exception {
		postAs(potter, "/api/artisan/conversations", "{\"clientId\":\"" + clientId + "\"}")
			.andExpect(status().isConflict());
		paidOrders();
		postAs(potter, "/api/artisan/conversations", "{\"clientId\":\"" + clientId + "\"}")
			.andExpect(status().isCreated());
	}

	@Test
	void closingTheAccountRemovesTheAddressFromOrdersThatAreDone() throws Exception {
		List<Order> paid = paidOrders();
		Order cancelled = potterOrder(paid);
		postAs(client, CLIENT_ORDERS + "/" + cancelled.getId() + "/cancel", null).andExpect(status().isOk());
		User admin = user(Role.ADMIN);
		deleteAs(admin, "/api/admin/clients/" + clientId).andExpect(status().isOk());
		Order after = orders.require(cancelled.getId());
		assertThat(after.isAddressRemoved()).isTrue();
		assertThat(after.getShippingAddress().fullName()).isNull();
		assertThat(after.getShippingAddress().city()).isEqualTo("Casablanca");
		Order open = paid.stream().filter(o -> o.getArtisanId().equals(tannerId)).findFirst().orElseThrow();
		assertThat(orders.require(open.getId()).isAddressRemoved()).as("still to ship: kept for the carrier").isFalse();
	}
}
