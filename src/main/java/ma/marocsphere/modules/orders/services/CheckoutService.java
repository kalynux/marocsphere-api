package ma.marocsphere.modules.orders.services;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.mongodb.MongoException;
import ma.marocsphere.config.CommerceProperties;
import ma.marocsphere.config.OrderProperties;
import ma.marocsphere.core.common.Address;
import ma.marocsphere.core.common.CustomsData;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.images.GalleryImage;
import ma.marocsphere.core.images.ImageGallery;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.cart.models.CartLine;
import ma.marocsphere.modules.cart.services.CartService;
import ma.marocsphere.modules.catalog.dto.ProductViews.ArtisanRef;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.models.SaleOption;
import ma.marocsphere.modules.catalog.services.ProductService;
import ma.marocsphere.modules.catalog.services.ProductViewer;
import ma.marocsphere.modules.clients.models.Client;
import ma.marocsphere.modules.clients.services.ClientService;
import ma.marocsphere.modules.orders.dto.OrderDtos;
import ma.marocsphere.modules.orders.models.CheckoutQuote;
import ma.marocsphere.modules.orders.models.Order;
import ma.marocsphere.modules.orders.models.OrderStatus;
import ma.marocsphere.modules.orders.repositories.CheckoutQuoteRepository;
import ma.marocsphere.modules.payments.models.Payment;
import ma.marocsphere.modules.payments.providers.PaymentProvider;
import ma.marocsphere.modules.payments.services.PaymentService;
import ma.marocsphere.modules.shipping.carriers.ShippingCarrier;
import ma.marocsphere.modules.shipping.services.ShipmentService;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Checkout (3.13, ADR-002 D-4, D-22, D-43): the cart priced for an address (a quote), then one
 * order per artisan, paid together by one payment charged at once.
 *
 * <p>Checking out takes the stock in the same transaction that writes the orders, so two
 * clients can never both buy the last one. If the payment cannot even start, the orders are
 * discarded and the stock goes back. A quote is used once: sending it again answers the same
 * checkout.
 */
@Service
public class CheckoutService {

	private static final Logger log = LoggerFactory.getLogger(CheckoutService.class);

	static final String CURRENCY = "MAD";

	static final String REFERENCE_ALPHABET = "23456789ABCDEFGHJKMNPQRSTVWXYZ";

	static final int MAX_ATTEMPTS = 4;

	private static final SecureRandom RANDOM = new SecureRandom();

	private final CheckoutQuoteRepository quotes;
	private final OrderService orders;
	private final ClientService clients;
	private final CartService carts;
	private final ProductService products;
	private final ProductViewer viewer;
	private final ImageGallery gallery;
	private final ArtisanService artisans;
	private final ShipmentService shipments;
	private final PaymentService payments;
	private final CommerceProperties commerce;
	private final OrderProperties properties;
	private final MongoTemplate mongo;
	private final TransactionTemplate tx;
	private final Clock clock;

	public CheckoutService(CheckoutQuoteRepository quotes, OrderService orders, ClientService clients, CartService carts,
			ProductService products, ProductViewer viewer, ImageGallery gallery, ArtisanService artisans,
			ShipmentService shipments, PaymentService payments, CommerceProperties commerce, OrderProperties properties,
			MongoTemplate mongo, PlatformTransactionManager transactionManager, Clock clock) {
		this.quotes = quotes;
		this.orders = orders;
		this.clients = clients;
		this.carts = carts;
		this.products = products;
		this.viewer = viewer;
		this.gallery = gallery;
		this.artisans = artisans;
		this.shipments = shipments;
		this.payments = payments;
		this.commerce = commerce;
		this.properties = properties;
		this.mongo = mongo;
		this.tx = new TransactionTemplate(transactionManager);
		this.clock = clock;
	}

	/** A checkout: its orders, one per artisan, and the payment that pays them all. */
	public record Checkout(String checkoutId, List<Order> orders, Payment payment) {
	}

	// ── Quote ────────────────────────────────────────────────────────────────

	/**
	 * Prices the cart for one of the client's addresses: one group per artisan, with its
	 * shipping. A group that cannot be sent there says why, and then nothing can be checked out
	 * ({@code quoteId} null).
	 */
	public OrderDtos.QuoteView quote(String userId, String addressId) {
		Client client = clients.requireOwn(userId);
		Address to = client.getAddresses()
			.stream()
			.filter(a -> a.id() != null && a.id().equals(addressId))
			.findFirst()
			.orElseThrow(() -> UserService.invalidField("addressId", "None of your addresses has this id"));
		if (!carts.view(userId).readyForCheckout()) {
			throw new AppException(ErrorCode.CHECKOUT_CART_NOT_READY);
		}
		List<CartLine> lines = carts.lines(client.getId());
		Map<String, Product> byId = productsOf(lines);
		Map<String, List<CartLine>> byArtisan = new LinkedHashMap<>();
		lines.forEach(l -> byArtisan.computeIfAbsent(l.artisanId(), k -> new ArrayList<>()).add(l));
		Map<String, Artisan> people = artisans.findByIds(byArtisan.keySet());
		Map<String, ArtisanRef> refs = viewer.artisanRefs(byArtisan.keySet());

		List<OrderDtos.QuoteGroup> views = new ArrayList<>();
		List<CheckoutQuote.Group> groups = new ArrayList<>();
		long itemsTotal = 0;
		long shippingTotal = 0;
		boolean shippable = true;
		for (Map.Entry<String, List<CartLine>> e : byArtisan.entrySet()) {
			Artisan a = people.get(e.getKey());
			Address from = a == null ? null : a.getPickupAddress();
			boolean international = !countryOf(from).equalsIgnoreCase(to.countryCode());
			OrderDtos.QuoteProblem problem = from == null ? OrderDtos.QuoteProblem.NO_PICKUP_ADDRESS
					: international && !a.isExportEligible() ? OrderDtos.QuoteProblem.NO_EXPORT : null;
			boolean needsCustoms = problem == null && international;
			List<OrderDtos.QuoteItem> items = new ArrayList<>();
			List<Order.Item> parcel = new ArrayList<>();
			List<CheckoutQuote.Line> quoted = new ArrayList<>();
			long subtotal = 0;
			for (CartLine l : e.getValue()) {
				Product p = byId.get(l.productId());
				long price = p.getSale().price();
				OrderDtos.QuoteProblem itemProblem = needsCustoms && !CustomsData.isComplete(p.getSale().customs())
						? OrderDtos.QuoteProblem.NO_CUSTOMS_DATA : null;
				if (itemProblem != null) {
					problem = itemProblem;
				}
				items.add(new OrderDtos.QuoteItem(p.getId(), p.getName(), gallery.coverUrl(p.getImages()), price,
						l.quantity(), price * l.quantity(), itemProblem));
				parcel.add(item(p, l.quantity()));
				quoted.add(new CheckoutQuote.Line(p.getId(), l.quantity(), price));
				subtotal += price * l.quantity();
			}
			itemsTotal += subtotal;
			if (problem != null) {
				shippable = false;
				views.add(new OrderDtos.QuoteGroup(refs.get(e.getKey()), items, subtotal, null, null, null, international,
						international, problem));
				continue;
			}
			ShippingCarrier.Quote q = shipments.quote(OrderService.parcelOf(parcel), from, to);
			shippingTotal += q.fee();
			views.add(new OrderDtos.QuoteGroup(refs.get(e.getKey()), items, subtotal, q.fee(), q.service(),
					q.estimatedDays(), q.international(), q.international(), null));
			groups.add(new CheckoutQuote.Group(e.getKey(), quoted, subtotal, q.fee(), shipments.carrierName(),
					q.service(), q.estimatedDays(), q.international()));
		}
		if (!shippable) {
			return new OrderDtos.QuoteView(null, null, to, views, itemsTotal, null, null, CURRENCY, false);
		}
		Instant now = clock.instant();
		CheckoutQuote saved = quotes.insert(new CheckoutQuote(client.getId(), to, groups, itemsTotal + shippingTotal,
				CURRENCY, now, now.plus(Duration.ofMinutes(properties.quoteMinutes()))));
		return new OrderDtos.QuoteView(saved.getId(), saved.getExpiresAt(), to, views, itemsTotal, shippingTotal,
				itemsTotal + shippingTotal, CURRENCY, true);
	}

	// ── Checkout ─────────────────────────────────────────────────────────────

	/**
	 * Turns a quote into orders and a payment. The cart and its prices must be as quoted.
	 * Sent again with the same quote: the same checkout.
	 */
	public Checkout checkout(String userId, String quoteId) {
		Client client = clients.requireOwn(userId);
		CheckoutQuote quote = (quoteId == null || !ObjectId.isValid(quoteId) ? null
				: quotes.findById(quoteId).filter(q -> q.getClientId().equals(client.getId())).orElse(null));
		if (quote == null) {
			throw new AppException(ErrorCode.NOT_FOUND, "Quote not found");
		}
		if (quote.getUsedAt() != null) {
			return existing(quote.getCheckoutId());
		}
		Instant now = clock.instant();
		if (!now.isBefore(quote.getExpiresAt())) {
			throw new AppException(ErrorCode.CHECKOUT_QUOTE_EXPIRED);
		}
		List<CartLine> lines = carts.lines(client.getId());
		Map<String, Product> byId = productsOf(lines);
		if (!asQuoted(quote, lines, byId)) {
			throw new AppException(ErrorCode.CHECKOUT_QUOTE_STALE);
		}
		Map<String, Artisan> people = artisans.findByIds(
				quote.getGroups().stream().map(CheckoutQuote.Group::artisanId).toList());
		String checkoutId = new ObjectId().toHexString();
		Instant dueBy = now.plus(Duration.ofMinutes(properties.checkoutExpiryMinutes()));
		List<Order> created = new ArrayList<>();
		for (CheckoutQuote.Group g : quote.getGroups()) {
			created.add(order(checkoutId, client, people.get(g.artisanId()), g, quote.getAddress(), byId, now, dueBy));
		}

		List<Order> inserted = insert(quote, checkoutId, created);
		if (inserted == null) {
			// Another call used the quote first.
			return existing(quotes.findById(quote.getId()).map(CheckoutQuote::getCheckoutId).orElse(checkoutId));
		}
		Payment payment;
		try {
			payment = payments.create(Payment.Purpose.ORDER, checkoutId, client.getId(), quote.getTotal(), CURRENCY,
					PaymentProvider.CaptureMethod.AUTOMATIC);
		}
		catch (AppException ex) {
			orders.discardUnpaid(inserted);
			mongo.updateFirst(Query.query(Criteria.where("_id").is(new ObjectId(quote.getId()))),
					new Update().unset("usedAt").unset("checkoutId"), CheckoutQuote.class);
			throw ex;
		}
		mongo.updateMulti(Query.query(Criteria.where("checkoutId").is(new ObjectId(checkoutId))),
				new Update().set("paymentId", new ObjectId(payment.getId())).inc("version", 1), Order.class);
		return new Checkout(checkoutId, orders.byCheckout(checkoutId), payment);
	}

	/** One of the client's checkouts (to pay it again after a reload, or to see where it stands). */
	public Checkout checkoutOf(String userId, String checkoutId) {
		String clientId = clients.requireOwn(userId).getId();
		Checkout c = checkoutId == null || !ObjectId.isValid(checkoutId) ? null : existing(checkoutId);
		if (c == null || c.orders().isEmpty() || !c.orders().getFirst().getClientId().equals(clientId)) {
			throw new AppException(ErrorCode.NOT_FOUND, "Checkout not found");
		}
		return c;
	}

	private Checkout existing(String checkoutId) {
		return new Checkout(checkoutId, orders.byCheckout(checkoutId),
				payments.findByPurpose(Payment.Purpose.ORDER, checkoutId).orElse(null));
	}

	/**
	 * Marks the quote used, takes the stock and writes the orders, all or nothing. Null when the
	 * quote was used meanwhile.
	 */
	private List<Order> insert(CheckoutQuote quote, String checkoutId, List<Order> created) {
		for (int attempt = 1;; attempt++) {
			try {
				Boolean ok = tx.execute(status -> {
					long used = mongo.updateFirst(Query.query(Criteria.where("_id").is(new ObjectId(quote.getId()))
						.and("usedAt").is(null)), new Update().set("usedAt", clock.instant())
						.set("checkoutId", new ObjectId(checkoutId)), CheckoutQuote.class).getModifiedCount();
					if (used == 0) {
						return false;
					}
					for (Order o : created) {
						o.getItems().forEach(i -> products.takeStock(i.productId(), i.quantity()));
					}
					mongo.insertAll(created);
					return true;
				});
				return Boolean.TRUE.equals(ok) ? orders.byCheckout(checkoutId) : null;
			}
			catch (AppException ex) {
				throw ex;
			}
			catch (RuntimeException ex) {
				if (!retryable(ex)) {
					throw ex;
				}
				// A commit whose result was lost may have gone through.
				List<Order> committed = orders.byCheckout(checkoutId);
				if (!committed.isEmpty()) {
					return committed;
				}
				if (attempt >= MAX_ATTEMPTS) {
					log.warn("checkout {} gave up after {} attempts: {}", checkoutId, attempt, ex.toString());
					throw new AppException(ErrorCode.CONFLICT, "Many people are buying this right now: try again");
				}
				created.forEach(o -> o.setReference(reference()));
				pause(attempt);
			}
		}
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	private Order order(String checkoutId, Client client, Artisan artisan, CheckoutQuote.Group g, Address to,
			Map<String, Product> byId, Instant now, Instant dueBy) {
		Order o = new Order();
		o.setId(new ObjectId().toHexString());
		o.setReference(reference());
		o.setCheckoutId(checkoutId);
		o.setClientId(client.getId());
		o.setClientUserId(client.getUserId());
		o.setArtisanId(g.artisanId());
		o.setArtisanUserId(artisan == null ? null : artisan.getUserId());
		o.setItems(g.lines().stream().map(l -> item(byId.get(l.productId()), l.quantity())).toList());
		o.setItemsSubtotal(g.itemsSubtotal());
		o.setShippingFee(g.shippingFee());
		o.setTotal(g.itemsSubtotal() + g.shippingFee());
		o.setCurrency(CURRENCY);
		o.setCommissionPercent(commerce.commissionPercent());
		o.setShippingAddress(to);
		o.setShipping(new Order.Shipping(g.carrier(), g.service(), g.estimatedDays(), g.international()));
		o.setPaymentDueBy(dueBy);
		o.setStatusHistory(List.of(new Order.StatusChange(null, OrderStatus.AWAITING_PAYMENT, now, client.getUserId(),
				"CLIENT", null)));
		return o;
	}

	private static Order.Item item(Product p, int quantity) {
		SaleOption s = p.getSale();
		String imageKey = p.getImages().stream().filter(GalleryImage::cover).findFirst().map(GalleryImage::key)
			.orElse(null);
		return new Order.Item(p.getId(), p.getName(), s.price(), quantity, imageKey, orZero(s.weightGrams()),
				orZero(s.lengthCm()), orZero(s.widthCm()), orZero(s.heightCm()), s.customs());
	}

	/** Same products, quantities and prices, and every one still for sale; abroad, still with its customs data. */
	private static boolean asQuoted(CheckoutQuote quote, List<CartLine> lines, Map<String, Product> byId) {
		Map<String, CheckoutQuote.Line> quoted = new HashMap<>();
		Set<String> abroad = new HashSet<>();
		for (CheckoutQuote.Group g : quote.getGroups()) {
			for (CheckoutQuote.Line l : g.lines()) {
				quoted.put(l.productId(), l);
				if (g.international()) {
					abroad.add(l.productId());
				}
			}
		}
		if (quoted.size() != lines.size()) {
			return false;
		}
		for (CartLine l : lines) {
			CheckoutQuote.Line q = quoted.get(l.productId());
			Product p = byId.get(l.productId());
			if (q == null || p == null || !p.isPublic() || !p.isSaleEnabled() || q.quantity() != l.quantity()
					|| !Objects.equals(p.getSale().price(), q.unitPrice())
					|| abroad.contains(p.getId()) && !CustomsData.isComplete(p.getSale().customs())) {
				return false;
			}
		}
		return true;
	}

	private Map<String, Product> productsOf(List<CartLine> lines) {
		return products.findByIds(lines.stream().map(CartLine::productId).toList())
			.stream()
			.collect(Collectors.toMap(Product::getId, Function.identity()));
	}

	private static String countryOf(Address a) {
		return a == null || a.countryCode() == null ? "MA" : a.countryCode();
	}

	private static int orZero(Integer n) {
		return n == null ? 0 : n;
	}

	static String reference() {
		StringBuilder b = new StringBuilder("MS-O-");
		for (int i = 0; i < 6; i++) {
			b.append(REFERENCE_ALPHABET.charAt(RANDOM.nextInt(REFERENCE_ALPHABET.length())));
		}
		return b.toString();
	}

	static boolean retryable(Throwable ex) {
		for (Throwable t = ex; t != null; t = t.getCause()) {
			if (t instanceof DuplicateKeyException) {
				return true;
			}
			if (t instanceof MongoException m && (m.hasErrorLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL)
					|| m.hasErrorLabel(MongoException.UNKNOWN_TRANSACTION_COMMIT_RESULT_LABEL) || m.getCode() == 112
					|| m.getCode() == 11000)) {
				return true;
			}
		}
		return false;
	}

	private static void pause(int attempt) {
		try {
			Thread.sleep(RANDOM.nextInt(5, 20) * (long) attempt);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new AppException(ErrorCode.CONFLICT, "The checkout was interrupted: try again");
		}
	}
}
