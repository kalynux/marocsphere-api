package ma.marocsphere.modules.orders;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.Address;
import ma.marocsphere.core.common.CustomsData;
import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.models.Craft;
import ma.marocsphere.modules.artisans.repositories.ArtisanRepository;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.models.SaleOption;
import ma.marocsphere.modules.catalog.repositories.ProductRepository;
import ma.marocsphere.modules.clients.models.Client;
import ma.marocsphere.modules.clients.repositories.ClientRepository;
import ma.marocsphere.modules.notifications.models.Notification;
import ma.marocsphere.modules.notifications.models.NotificationKind;
import ma.marocsphere.modules.orders.models.Order;
import ma.marocsphere.modules.orders.services.OrderService;
import ma.marocsphere.modules.payments.services.PaymentService;
import ma.marocsphere.modules.shipping.models.Shipment;
import ma.marocsphere.modules.shipping.services.ShipmentService;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

/**
 * Orders tests' world: a potter in Safi (tajine, 350 MAD), a tanner in Fès who exports (bag, 1 200 MAD, with
 * its customs data), and a client with an address in Casablanca and one in Paris.
 */
public abstract class OrderApiTest extends ApiTest {

	protected static final String CART = "/api/client/cart";
	protected static final String CHECKOUT = "/api/client/checkout";
	protected static final String CLIENT_ORDERS = "/api/client/orders";
	protected static final String ARTISAN_ORDERS = "/api/artisan/orders";

	protected static final CustomsData LEATHER_BAG = new CustomsData("42022100", "Handmade leather handbag", "Goat leather", "MA");

	@Autowired
	protected ArtisanRepository artisans;

	@Autowired
	protected ProductRepository products;

	@Autowired
	protected ClientRepository clients;

	@Autowired
	protected OrderService orders;

	@Autowired
	protected ShipmentService shipments;

	@Autowired
	protected PaymentService payments;

	protected User potter;

	protected User tanner;

	protected User client;

	protected String potterId;

	protected String tannerId;

	protected String clientId;

	protected String tajine;

	protected String bag;

	protected String home;

	protected String paris;

	@BeforeEach
	protected void aShop() {
		potter = user(Role.ARTISAN);
		tanner = user(Role.ARTISAN);
		potterId = artisan(potter, false, pickup("Safi"));
		tannerId = artisan(tanner, true, pickup("Fès"));
		tajine = product(potterId, "Tajine", 35_000, 5);
		bag = product(tannerId, "Bag", 120_000, 2, LEATHER_BAG);
		client = user(Role.CLIENT);
		Client c = new Client(client.getId());
		home = new ObjectId().toHexString();
		paris = new ObjectId().toHexString();
		c.setAddresses(List.of(
				new Address(home, "Amina Test", "+212600000000", "1 rue Test", null, "Casablanca", "20000", "MA", true),
				new Address(paris, "Amina Test", "+33600000000", "2 rue Essai", null, "Paris", "75001", "FR", false)));
		clientId = clients.save(c).getId();
	}

	protected String artisan(User u, boolean exports, Address pickup) {
		Artisan a = new Artisan(u.getId(), Craft.POTTERY, pickup == null ? "Safi" : pickup.city(), null, exports);
		a.setPickupAddress(pickup);
		return artisans.save(a).getId();
	}

	protected static Address pickup(String city) {
		return new Address(null, "Atelier", "+212500000000", "Medina", null, city, "46000", "MA", null);
	}

	protected String product(String artisanId, String name, long price, int stock) {
		return product(artisanId, name, price, stock, null);
	}

	protected String product(String artisanId, String name, long price, int stock, CustomsData customs) {
		Product p = new Product(artisanId);
		p.setName(name);
		p.setStatus(PublicationStatus.PUBLISHED);
		p.setSale(new SaleOption(true, price, "MAD", stock, 1_000, 20, 20, 10, customs));
		return products.save(p).getId();
	}

	protected int stock(String productId) {
		return products.findById(productId).orElseThrow().getSale().stock();
	}

	protected void add(User who, String productId, int quantity) throws Exception {
		putAs(who, CART + "/items/" + productId, "{\"quantity\":" + quantity + "}").andExpect(status().isOk());
	}

	protected String quote(User who, String addressId) throws Exception {
		return read(postAs(who, CHECKOUT + "/quote", "{\"addressId\":\"" + addressId + "\"}").andExpect(status().isOk()),
				"$.data.quoteId");
	}

	protected record Checkout(String id, String secret) {
	}

	protected Checkout checkout(User who, String quoteId) throws Exception {
		var result = postAs(who, CHECKOUT, "{\"quoteId\":\"" + quoteId + "\"}").andExpect(status().isCreated());
		return new Checkout(read(result, "$.data.checkoutId"), read(result, "$.data.payment.clientSecret"));
	}

	protected void pay(String secret, String result) throws Exception {
		mvc.perform(withJson(post("/api/public/fake-payments/confirm"),
				"{\"clientSecret\":\"" + secret + "\",\"result\":\"" + result + "\"}"))
			.andExpect(status().isOk());
	}

	/** Tajine × 2 (potter) and bag × 1 (tanner), checked out to Casablanca and paid. */
	protected List<Order> paidOrders() throws Exception {
		add(client, tajine, 2);
		add(client, bag, 1);
		Checkout c = checkout(client, quote(client, home));
		pay(c.secret(), "SUCCEEDED");
		return orders.byCheckout(c.id());
	}

	protected Order potterOrder(List<Order> list) {
		return list.stream().filter(o -> o.getArtisanId().equals(potterId)).findFirst().orElseThrow();
	}

	protected List<NotificationKind> kinds(User u) {
		return mongo.find(Query.query(Criteria.where("userId").is(u.getId())), Notification.class)
			.stream()
			.map(Notification::getKind)
			.toList();
	}

	/** Makes the fake parcel's story start {@code ago} back, ending as {@code end} (D, E or R). */
	protected void age(Order o, Duration ago, char end) {
		Shipment s = shipments.findByOrderId(o.getId()).orElseThrow();
		String tracking = "FAKE-" + Instant.now().minus(ago).getEpochSecond() + "-" + end + "TEST" + end + end;
		mongo.updateFirst(Query.query(Criteria.where("_id").is(new ObjectId(s.getId()))),
				new Update().set("trackingNumber", tracking), Shipment.class);
	}

	protected Order ship(Order o) throws Exception {
		postAs(potter, ARTISAN_ORDERS + "/" + o.getId() + "/ship", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("SHIPPED"))
			.andExpect(jsonPath("$.data.tracking.trackingNumber").value(startsWith("FAKE-")));
		return orders.require(o.getId());
	}

	protected Order deliver(Order o) {
		age(o, Duration.ofHours(3), 'D');
		shipments.refreshMoving();
		return orders.require(o.getId());
	}
}
