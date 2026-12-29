package ma.marocsphere.modules.cart.services;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.images.ImageGallery;
import ma.marocsphere.modules.cart.dto.CartDtos.Adjustment;
import ma.marocsphere.modules.cart.dto.CartDtos.AdjustmentReason;
import ma.marocsphere.modules.cart.dto.CartDtos.LineStatus;
import ma.marocsphere.modules.cart.dto.CartDtos;
import ma.marocsphere.modules.cart.models.Cart;
import ma.marocsphere.modules.cart.models.CartLine;
import ma.marocsphere.modules.cart.repositories.CartRepository;
import ma.marocsphere.modules.catalog.dto.ProductViews.ArtisanRef;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.services.ProductService;
import ma.marocsphere.modules.catalog.services.ProductViewer;
import ma.marocsphere.modules.clients.services.ClientService;
import ma.marocsphere.modules.users.events.AccountEnabledChanged;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;

/**
 * A client's cart (3.11, ADR-002 D-4, D-22, D-66). Products for sale online, from any number of
 * artisans, at most {@value #MAX_LINES} different ones, {@value CartDtos#MAX_QUANTITY} of each
 * and never more than the stock. Prices and stock are read live on every call. A line whose
 * product leaves the marketplace or runs out stays, flagged, until the client removes it.
 * Nothing is reserved here: checkout takes the stock (3.13).
 */
@Service
public class CartService {

	public static final int MAX_LINES = 50;

	/** Two writes at once: the loser reloads and applies its change again. */
	static final int ATTEMPTS = 3;

	static final String CURRENCY = "MAD";

	private final CartRepository carts;
	private final ClientService clients;
	private final ProductService products;
	private final ProductViewer viewer;
	private final ImageGallery gallery;
	private final UserService users;
	private final Clock clock;

	public CartService(CartRepository carts, ClientService clients, ProductService products, ProductViewer viewer,
			ImageGallery gallery, UserService users, Clock clock) {
		this.carts = carts;
		this.clients = clients;
		this.products = products;
		this.viewer = viewer;
		this.gallery = gallery;
		this.users = users;
		this.clock = clock;
	}

	// ── Reading ──────────────────────────────────────────────────────────────

	public CartDtos.CartView view(String userId) {
		String clientId = clients.requireOwn(userId).getId();
		return view(carts.findByClientId(clientId).orElse(null));
	}

	/** The cart's lines as stored, oldest first (checkout, 3.13). */
	public List<CartLine> lines(String clientId) {
		return carts.findByClientId(clientId).map(Cart::getLines).orElse(List.of()).stream()
			.sorted(Comparator.comparing(CartLine::addedAt)).toList();
	}

	// ── Changing ─────────────────────────────────────────────────────────────

	/**
	 * Takes a paid checkout's products out of the cart (3.13): each quantity goes down by what
	 * was ordered, a line at 0 goes. What the client added meanwhile stays.
	 */
	public void removeOrdered(String clientId, Map<String, Integer> ordered) {
		change(clientId, cart -> {
			List<CartLine> lines = new ArrayList<>();
			boolean changed = false;
			for (CartLine l : cart.getLines()) {
				int left = l.quantity() - ordered.getOrDefault(l.productId(), 0);
				changed |= left != l.quantity();
				if (left > 0) {
					lines.add(l.withQuantity(left));
				}
			}
			cart.setLines(lines);
			return changed;
		});
	}

	/** Adds the product, or sets its quantity: the quantity wanted, not an increment. */
	public CartDtos.CartView setQuantity(String userId, String productId, int quantity) {
		String clientId = clients.requireOwn(userId).getId();
		Product product = purchasable(productId);
		int stock = stock(product);
		if (quantity > stock) {
			throw new AppException(ErrorCode.CART_NOT_ENOUGH_STOCK,
					stock == 0 ? "This product is out of stock" : "Only " + stock + " left in stock",
					Map.of("productId", product.getId(), "stock", stock));
		}
		return view(change(clientId, cart -> {
			List<CartLine> lines = new ArrayList<>(cart.getLines());
			int i = indexOf(lines, product.getId());
			if (i >= 0) {
				lines.set(i, lines.get(i).withQuantity(quantity));
			}
			else {
				if (lines.size() >= MAX_LINES) {
					throw new AppException(ErrorCode.CART_LINE_LIMIT_REACHED,
							"At most " + MAX_LINES + " different products: remove some first");
				}
				lines.add(new CartLine(product.getId(), product.getArtisanId(), quantity, clock.instant()));
			}
			cart.setLines(lines);
			return true;
		}));
	}

	/** Removing what is not in the cart does nothing. */
	public CartDtos.CartView remove(String userId, String productId) {
		String clientId = clients.requireOwn(userId).getId();
		return view(change(clientId, cart -> {
			List<CartLine> lines = new ArrayList<>(cart.getLines());
			boolean removed = lines.removeIf(l -> l.productId().equals(productId));
			cart.setLines(lines);
			return removed;
		}));
	}

	public CartDtos.CartView clear(String userId) {
		String clientId = clients.requireOwn(userId).getId();
		return view(change(clientId, cart -> {
			boolean had = !cart.getLines().isEmpty();
			cart.setLines(List.of());
			return had;
		}));
	}

	/**
	 * The visitor's cart, handed over once at sign-in (D-66). Quantities of a product already in
	 * the cart are added together. Nothing is refused: what cannot be added as sent is added as
	 * far as it can, or left out, and reported in {@code adjustments}.
	 */
	public CartDtos.MergeResult merge(String userId, List<CartDtos.MergeItem> items) {
		String clientId = clients.requireOwn(userId).getId();
		Map<String, Integer> wanted = new LinkedHashMap<>();
		for (CartDtos.MergeItem item : items) {
			wanted.merge(item.productId().trim(), item.quantity(), Integer::sum);
		}
		Map<String, Product> found = products.findByIds(wanted.keySet()).stream()
			.collect(Collectors.toMap(Product::getId, Function.identity()));
		List<Adjustment> adjustments = new ArrayList<>();
		Cart saved = change(clientId, cart -> {
			adjustments.clear();
			List<CartLine> lines = new ArrayList<>(cart.getLines());
			boolean changed = false;
			for (Map.Entry<String, Integer> e : wanted.entrySet()) {
				Product p = found.get(e.getKey());
				if (p == null || !p.isPublic() || !p.isSaleEnabled()) {
					adjustments.add(new Adjustment(e.getKey(), AdjustmentReason.PRODUCT_UNAVAILABLE, null));
					continue;
				}
				int stock = stock(p);
				if (stock == 0) {
					adjustments.add(new Adjustment(p.getId(), AdjustmentReason.OUT_OF_STOCK, null));
					continue;
				}
				int i = indexOf(lines, p.getId());
				int asked = (i >= 0 ? lines.get(i).quantity() : 0) + e.getValue();
				int kept = Math.min(asked, Math.min(stock, CartDtos.MAX_QUANTITY));
				if (i < 0 && lines.size() >= MAX_LINES) {
					adjustments.add(new Adjustment(p.getId(), AdjustmentReason.LINE_LIMIT_REACHED, null));
					continue;
				}
				if (kept < asked) {
					adjustments.add(new Adjustment(p.getId(), AdjustmentReason.QUANTITY_REDUCED, kept));
				}
				if (i >= 0) {
					changed |= lines.get(i).quantity() != kept;
					lines.set(i, lines.get(i).withQuantity(kept));
				}
				else {
					lines.add(new CartLine(p.getId(), p.getArtisanId(), kept, clock.instant()));
					changed = true;
				}
			}
			cart.setLines(lines);
			return changed;
		});
		return new CartDtos.MergeResult(view(saved), List.copyOf(adjustments));
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	/** Applies {@code edit} to the client's cart (made when absent) and saves it if it changed. */
	private Cart change(String clientId, Predicate<Cart> edit) {
		for (int attempt = 1;; attempt++) {
			Optional<Cart> existing = carts.findByClientId(clientId);
			Cart cart = existing.orElseGet(() -> new Cart(clientId));
			if (!edit.test(cart)) {
				return existing.orElse(null);
			}
			try {
				return carts.save(cart);
			}
			catch (OptimisticLockingFailureException | DuplicateKeyException ex) {
				if (attempt == ATTEMPTS) {
					throw new AppException(ErrorCode.CONFLICT, "The cart changed meanwhile: try again");
				}
			}
		}
	}

	/** On the marketplace and sold online, else 404 / 409. */
	private Product purchasable(String productId) {
		Product p = productId == null || !ObjectId.isValid(productId) ? null
				: products.findByIds(List.of(productId)).stream().findFirst().orElse(null);
		if (p == null || !p.isPublic()) {
			throw new AppException(ErrorCode.NOT_FOUND, "No product on the marketplace has this id");
		}
		if (!p.isSaleEnabled()) {
			throw new AppException(ErrorCode.CART_PRODUCT_NOT_FOR_SALE);
		}
		return p;
	}

	private static int stock(Product p) {
		Integer stock = p.getSale() == null ? null : p.getSale().stock();
		return stock == null ? 0 : Math.max(stock, 0);
	}

	private static int indexOf(List<CartLine> lines, String productId) {
		for (int i = 0; i < lines.size(); i++) {
			if (lines.get(i).productId().equals(productId)) {
				return i;
			}
		}
		return -1;
	}

	/** Groups per artisan, in the order their first product was added; today's prices and stock. */
	private CartDtos.CartView view(Cart cart) {
		List<CartLine> lines = cart == null ? List.of() : cart.getLines().stream()
			.sorted(Comparator.comparing(CartLine::addedAt)).toList();
		Map<String, Product> byId = products.findByIds(lines.stream().map(CartLine::productId).toList()).stream()
			.collect(Collectors.toMap(Product::getId, Function.identity()));
		Map<String, ArtisanRef> artisans = viewer.artisanRefs(lines.stream().map(CartLine::artisanId).distinct().toList());
		Map<String, List<CartDtos.Line>> groups = new LinkedHashMap<>();
		boolean ready = !lines.isEmpty();
		long total = 0;
		int items = 0;
		for (CartLine l : lines) {
			CartDtos.Line line = line(l, byId.get(l.productId()));
			groups.computeIfAbsent(l.artisanId(), k -> new ArrayList<>()).add(line);
			ready &= line.status() == LineStatus.AVAILABLE;
			if (line.lineTotal() != null) {
				total += line.lineTotal();
			}
			items += l.quantity();
		}
		List<CartDtos.Group> out = groups.entrySet().stream()
			.map(e -> new CartDtos.Group(artisans.get(e.getKey()), e.getValue(),
					e.getValue().stream().mapToLong(x -> x.lineTotal() == null ? 0 : x.lineTotal()).sum()))
			.toList();
		return new CartDtos.CartView(out, lines.size(), items, total, CURRENCY, null, ready,
				cart == null ? null : cart.getUpdatedAt());
	}

	private CartDtos.Line line(CartLine l, Product p) {
		if (p == null || !p.isPublic() || !p.isSaleEnabled()) {
			return new CartDtos.Line(l.productId(), p == null ? null : p.getName(), null, null, null, null, l.quantity(), null,
					null, LineStatus.UNAVAILABLE, l.addedAt());
		}
		int stock = stock(p);
		LineStatus status = stock == 0 ? LineStatus.OUT_OF_STOCK
				: l.quantity() > stock ? LineStatus.NOT_ENOUGH_STOCK : LineStatus.AVAILABLE;
		long price = p.getSale().price();
		return new CartDtos.Line(l.productId(), p.getName(), gallery.coverUrl(p.getImages()),
				gallery.coverSizes(p.getImages()), price,
				p.getSale().currency(), l.quantity(), status == LineStatus.AVAILABLE ? price * l.quantity() : null, stock,
				status, l.addedAt());
	}

	/** A closed client's cart goes, like their favorites. */
	@EventListener
	public void onAccountEnabledChanged(AccountEnabledChanged event) {
		if (!event.enabled() && event.role() == Role.CLIENT
				&& users.findById(event.userId()).map(User::getStatus).orElse(null) == UserStatus.CLOSED) {
			clients.profileId(event.userId()).ifPresent(carts::deleteByClientId);
		}
	}
}
