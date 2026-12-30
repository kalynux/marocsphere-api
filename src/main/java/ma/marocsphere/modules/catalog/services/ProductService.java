package ma.marocsphere.modules.catalog.services;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.images.GalleryImage;
import ma.marocsphere.core.images.ImageGallery;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.catalog.dto.ProductRequest;
import ma.marocsphere.modules.catalog.events.ProductEvents;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.models.ProductCategory;
import ma.marocsphere.modules.catalog.repositories.ProductRepository;
import ma.marocsphere.modules.catalog.sustainability.Sustainability;
import ma.marocsphere.modules.catalog.sustainability.SustainabilityEngine;
import ma.marocsphere.modules.users.events.AccountEnabledChanged;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.TextCriteria;
import org.springframework.data.mongodb.core.query.TextQuery;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;

/** Products: the artisan's own (drafts included), and the marketplace (published only). */
@Service
public class ProductService {

	private final ProductRepository products;
	private final ArtisanService artisans;
	private final ImageGallery gallery;
	private final MongoTemplate mongo;
	private final ApplicationEventPublisher events;
	private final Transactions transactions;
	private final Clock clock;

	public ProductService(ProductRepository products, ArtisanService artisans, ImageGallery gallery, MongoTemplate mongo,
			ApplicationEventPublisher events, Transactions transactions,
			Clock clock) {
		this.products = products;
		this.artisans = artisans;
		this.gallery = gallery;
		this.mongo = mongo;
		this.events = events;
		this.transactions = transactions;
		this.clock = clock;
	}

	// ── The artisan's own ────────────────────────────────────────────────────

	public Product create(String userId, ProductRequest req) {
		Artisan artisan = artisans.requireOwn(userId);
		Product product = new Product(artisan.getId());
		apply(product, req);
		return products.insert(product);
	}

	/** One of my products, not deleted; another artisan's answers 404, as if it did not exist. */
	public Product requireOwn(String userId, String productId) {
		Artisan artisan = artisans.requireOwn(userId);
		return findById(productId).filter(p -> p.getDeletedAt() == null && p.getArtisanId().equals(artisan.getId()))
			.orElseThrow(ProductService::notFound);
	}

	public Page<Product> ownPage(String userId, PublicationStatus status, Pageable pageable) {
		Criteria criteria = Criteria.where("artisanId").is(artisans.requireOwn(userId).getId()).and("deletedAt").is(null);
		if (status != null) {
			criteria = criteria.and("status").is(status);
		}
		return page(Query.query(criteria), pageable);
	}

	/**
	 * Replaces what the form edits. A published product must stay publishable (unpublish it
	 * first to switch both options off). A new category changes the sustainability estimates.
	 */
	public Product update(String userId, String productId, ProductRequest req) {
		Product product = requireOwn(userId, productId);
		ProductCategory before = product.getCategory();
		apply(product, req);
		if (product.isPublished()) {
			ProductRules.requirePublishable(product, shipsAbroad(userId));
		}
		Sustainability s = product.getSustainability();
		if (s != null && before != product.getCategory()) {
			product.setSustainability(new Sustainability(s.materials(), s.production(), s.logistics(),
					SustainabilityEngine.compute(s.materials(), s.production(), s.logistics(), product.getCategory(),
							Instant.now())));
		}
		return save(product);
	}

	public Product publish(String userId, String productId) {
		Product product = requireOwn(userId, productId);
		if (product.isHidden()) {
			throw new AppException(ErrorCode.PRODUCT_HIDDEN);
		}
		if (product.isPublished()) {
			return product;
		}
		ProductRules.requirePublishable(product, shipsAbroad(userId));
		product.setStatus(PublicationStatus.PUBLISHED);
		product.setPublishedAt(Instant.now());
		return save(product);
	}

	public Product unpublish(String userId, String productId) {
		Product product = requireOwn(userId, productId);
		if (!product.isPublished()) {
			return product;
		}
		product.setStatus(PublicationStatus.UNPUBLISHED);
		return save(product);
	}

	/** Soft delete (ADR-001 D-4): orders and reviews may point at it. Its images are removed. */
	public void delete(String userId, String productId) {
		Product product = requireOwn(userId, productId);
		List<GalleryImage> images = product.getImages();
		product.setDeletedAt(Instant.now());
		product.setImages(List.of());
		save(product);
		gallery.deleteFiles(images);
	}

	// ── Marketplace ──────────────────────────────────────────────────────────

	public enum Offering {
		SALE, WORKSHOP
	}

	/**
	 * With an {@code offering}, only products that have it, and its price: the sale price, or the
	 * workshop's price per person. Without one, a price range keeps a product when either price is in
	 * it (D-88); a price sort needs one price for all, so everything then reads the sale price.
	 */
	public record PublicFilter(String q, ProductCategory category, String artisanId, Offering offering, Long minPrice,
			Long maxPrice, boolean priceSorted) {

		/** The one option this filter reads; null: any. */
		Offering readOffering() {
			return offering == null && priceSorted ? Offering.SALE : offering;
		}

		boolean hasPriceRange() {
			return minPrice != null || maxPrice != null;
		}

		/** Adds the option, and the price range when there is one. */
		Criteria withOption(Criteria criteria, Offering option) {
			Criteria c = criteria.and(option == Offering.WORKSHOP ? "workshop.enabled" : "sale.enabled").is(true);
			if (!hasPriceRange()) {
				return c;
			}
			c = c.and(priceField(option));
			if (minPrice != null) {
				c.gte(minPrice);
			}
			if (maxPrice != null) {
				c.lte(maxPrice);
			}
			return c;
		}
	}

	public static String priceField(Offering offering) {
		return offering == Offering.WORKSHOP ? "workshop.pricePerPerson" : "sale.price";
	}

	/**
	 * Published products of enabled artisans. {@code q} searches the name and the description
	 * (whole words); with {@code q} and no explicit sort, the best matches come first.
	 */
	public Page<Product> publicPage(PublicFilter f, Pageable pageable, boolean byRelevance) {
		Criteria criteria = publicCriteria();
		if (f.category() != null) {
			criteria = criteria.and("category").is(f.category());
		}
		if (f.artisanId() != null) {
			criteria = criteria.and("artisanId").is(f.artisanId());
		}
		if (f.readOffering() != null) {
			criteria = f.withOption(criteria, f.readOffering());
		}
		else if (f.hasPriceRange()) {
			criteria = criteria.orOperator(f.withOption(new Criteria(), Offering.SALE),
					f.withOption(new Criteria(), Offering.WORKSHOP));
		}
		Query query;
		if (f.q() != null && !f.q().isBlank()) {
			TextQuery text = TextQuery.queryText(TextCriteria.forDefaultLanguage().matching(f.q().trim()));
			if (byRelevance) {
				text.sortByScore();
			}
			query = text.addCriteria(criteria);
		}
		else {
			query = Query.query(criteria);
		}
		return page(query, pageable);
	}

	/** Those of these products that are on the marketplace (favorites, 3.6). */
	public List<Product> publicByIds(Collection<String> ids) {
		List<String> valid = ids.stream().filter(id -> id != null && ObjectId.isValid(id)).distinct().toList();
		return products.findAllById(valid).stream().filter(Product::isPublic).toList();
	}

	/** These products as stored, on the marketplace or not (the cart flags those that left it, 3.11). */
	public List<Product> findByIds(Collection<String> ids) {
		List<String> valid = ids.stream().filter(id -> id != null && ObjectId.isValid(id)).distinct().toList();
		return products.findAllById(valid);
	}

	/**
	 * Takes {@code quantity} from the stock, only if that much is left (checkout, 3.13): two
	 * checkouts cannot both take the last one. {@code version} moves, so an edit loaded before
	 * cannot write the old stock back.
	 */
	public void takeStock(String productId, int quantity) {
		long changed = mongo.updateFirst(Query.query(Criteria.where("_id").is(new ObjectId(productId))
			.and("sale.stock").gte(quantity)), new Update().inc("sale.stock", -quantity).inc("version", 1)
			.set("updatedAt", Instant.now()), Product.class).getModifiedCount();
		if (changed == 0) {
			int left = findById(productId).map(p -> p.getSale() == null || p.getSale().stock() == null ? 0
					: Math.max(p.getSale().stock(), 0)).orElse(0);
			throw new AppException(ErrorCode.CART_NOT_ENOUGH_STOCK,
					left == 0 ? "A product is out of stock" : "Only " + left + " left in stock",
					Map.of("productId", productId, "stock", left));
		}
	}

	/** Puts back what an order took (cancelled, never paid). A deleted product gets nothing back. */
	public void returnStock(String productId, int quantity) {
		mongo.updateFirst(Query.query(Criteria.where("_id").is(new ObjectId(productId)).and("sale").ne(null)),
				new Update().inc("sale.stock", quantity).inc("version", 1).set("updatedAt", Instant.now()), Product.class);
	}

	public Product publicProduct(String id) {
		return findById(id).filter(Product::isPublic).orElseThrow(ProductService::notFound);
	}

	/** The artisan must be on the marketplace too: a suspended artisan's page is a 404. */
	/** What the artisans of this cooperative have on the marketplace, a workshop's artisan being who leads it (D-211). */
	public Page<Product> ofCooperative(String cooperativeId, Offering offering, Pageable pageable) {
		List<String> members = mongo.find(Query.query(Criteria.where("cooperativeId").is(cooperativeId)), Artisan.class)
			.stream()
			.map(Artisan::getId)
			.toList();
		Criteria criteria = publicCriteria().and("artisanId").in(members);
		if (offering != null) {
			criteria = criteria.and(offering == Offering.WORKSHOP ? "workshop.enabled" : "sale.enabled").is(true);
		}
		return page(Query.query(criteria), pageable);
	}

	public Artisan requirePublicArtisan(String artisanId) {
		Artisan artisan = artisans.require(artisanId);
		if (!artisan.isAccountEnabled()) {
			throw new AppException(ErrorCode.NOT_FOUND, "Artisan not found");
		}
		return artisan;
	}

	// ── Kept in step with the artisan's account ──────────────────────────────

	/**
	 * Suspending, reactivating or closing an artisan hides or shows all their products at once.
	 * {@code version} moves too, so an edit loaded before cannot write the old value back.
	 */
	@EventListener
	public void onAccountEnabledChanged(AccountEnabledChanged event) {
		if (event.role() != Role.ARTISAN) {
			return;
		}
		artisans.findByUserId(event.userId()).ifPresent(a -> mongo.updateMulti(
				Query.query(Criteria.where("artisanId").is(a.getId())),
				new Update().set("artisanEnabled", event.enabled()).inc("version", 1), Product.class));
	}

	// ── Staff (P1.9, D-80) ───────────────────────────────────────────────────

	/** {@code hidden} null: both. Deleted ones are never listed. */
	public record StaffFilter(PublicationStatus status, String artisanId, ProductCategory category, String q,
			Boolean hidden) {
	}

	/** Every product that is not deleted, drafts included; {@code q} is a part of the name or the description. */
	public Page<Product> staffPage(StaffFilter f, Pageable pageable) {
		Criteria criteria = Criteria.where("deletedAt").is(null);
		if (f.status() != null) {
			criteria = criteria.and("status").is(f.status());
		}
		if (f.artisanId() != null) {
			criteria = criteria.and("artisanId").is(UserService.validId(f.artisanId(), "artisanId"));
		}
		if (f.category() != null) {
			criteria = criteria.and("category").is(f.category());
		}
		if (f.hidden() != null) {
			criteria = f.hidden() ? criteria.and("hiddenAt").ne(null) : criteria.and("hiddenAt").is(null);
		}
		if (f.q() != null && !f.q().isBlank()) {
			Pattern part = Pattern.compile(Pattern.quote(f.q().trim()), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
			criteria = criteria.orOperator(Criteria.where("name").regex(part), Criteria.where("description").regex(part));
		}
		return page(Query.query(criteria), pageable);
	}

	/** Any product, deleted ones too: an order or a booking may point at it. */
	public Product require(String id) {
		return findById(id).orElseThrow(ProductService::notFound);
	}

	/**
	 * Takes it off the marketplace at once, published or not, until {@link #unhide}. Again with
	 * another reason replaces the reason. Bookings, orders and payments already started go on.
	 */
	public Product hide(String staffUserId, String id, String reason) {
		Product product = requireNotDeleted(id);
		String why = reason.trim();
		if (why.equals(product.getHiddenReason())) {
			return product;
		}
		product.hide(clock.instant(), why, staffUserId);
		return moderated(product);
	}

	/** Back to what its artisan left: on the marketplace if it is published. */
	public Product unhide(String id) {
		Product product = requireNotDeleted(id);
		if (!product.isHidden()) {
			return product;
		}
		product.unhide();
		return moderated(product);
	}

	private Product moderated(Product product) {
		try {
			return transactions.write(() -> {
				Product saved = products.save(product);
				events.publishEvent(new ProductEvents.Moderated(saved));
				return saved;
			});
		}
		catch (OptimisticLockingFailureException ex) {
			throw changedMeanwhile();
		}
	}

	private Product requireNotDeleted(String id) {
		Product product = require(id);
		if (product.getDeletedAt() != null) {
			throw new AppException(ErrorCode.CONFLICT, "Its artisan deleted this product");
		}
		return product;
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	Product save(Product product) {
		try {
			return products.save(product);
		}
		catch (OptimisticLockingFailureException ex) {
			throw changedMeanwhile();
		}
	}

	private static AppException changedMeanwhile() {
		return new AppException(ErrorCode.CONFLICT, "The product changed meanwhile: reload it and try again");
	}

	/** On the marketplace: published, not deleted, not hidden by staff, its artisan's account enabled (lists, statistics). */
	public static Criteria publicCriteria() {
		return Criteria.where("status").is(PublicationStatus.PUBLISHED).and("artisanEnabled").is(true)
			.and("deletedAt").is(null)
			.and("hiddenAt").is(null);
	}

	private Page<Product> page(Query query, Pageable pageable) {
		Query count = Query.of(query).limit(0).skip(0);
		List<Product> content = mongo.find(query.with(pageable), Product.class);
		return PageableExecutionUtils.getPage(content, pageable, () -> mongo.count(count, Product.class));
	}

	private Optional<Product> findById(String id) {
		return id == null || !ObjectId.isValid(id) ? Optional.empty() : products.findById(id);
	}

	/** Read now, never copied on the product: an artisan may start to export at any time. */
	private boolean shipsAbroad(String userId) {
		return artisans.requireOwn(userId).isExportEligible();
	}

	private static void apply(Product product, ProductRequest req) {
		ProductRules.Options options = ProductRules.options(req);
		product.setName(req.name().trim());
		product.setDescription(ProductRules.blankToNull(req.description()));
		product.setCategory(req.category());
		product.setMaterials(req.materials() == null ? List.of() : req.materials().stream().map(String::trim).toList());
		product.setManufacturingProcess(ProductRules.blankToNull(req.manufacturingProcess()));
		product.setSale(options.sale());
		product.setWorkshop(options.workshop());
	}

	static AppException notFound() {
		return new AppException(ErrorCode.NOT_FOUND, "Product not found");
	}
}
