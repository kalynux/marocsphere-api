package ma.marocsphere.modules.catalog.services;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import ma.marocsphere.core.images.ImageGallery;
import ma.marocsphere.core.images.ImageView;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.catalog.dto.ProductViews;
import ma.marocsphere.modules.catalog.dto.ProductViews.ArtisanRef;
import ma.marocsphere.modules.catalog.dto.ProductViews.PublicSale;
import ma.marocsphere.modules.catalog.dto.ProductViews.PublicWorkshop;
import ma.marocsphere.modules.catalog.dto.ProductViews.RatedArtisanRef;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.cooperatives.models.Cooperative;
import ma.marocsphere.modules.cooperatives.services.CooperativeService;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.stereotype.Component;

/** Turns products into answers: image URLs, and the artisan behind each, looked up once per page. */
@Component
public class ProductViewer {

	private final ImageGallery gallery;
	private final ArtisanService artisans;
	private final UserService users;
	private final CooperativeService cooperatives;

	public ProductViewer(ImageGallery gallery, ArtisanService artisans, UserService users, CooperativeService cooperatives) {
		this.gallery = gallery;
		this.artisans = artisans;
		this.users = users;
		this.cooperatives = cooperatives;
	}

	public ProductViews.OwnProduct own(Product p) {
		return own(p, shipsAbroad(p));
	}

	/** Products of one artisan, who is read once. */
	public List<ProductViews.OwnProduct> own(List<Product> ofOneArtisan) {
		boolean abroad = !ofOneArtisan.isEmpty() && shipsAbroad(ofOneArtisan.getFirst());
		return ofOneArtisan.stream().map(p -> own(p, abroad)).toList();
	}

	private boolean shipsAbroad(Product p) {
		Artisan a = artisans.findByIds(List.of(p.getArtisanId())).get(p.getArtisanId());
		return a != null && a.isExportEligible();
	}

	private ProductViews.OwnProduct own(Product p, boolean shipsAbroad) {
		return new ProductViews.OwnProduct(p.getId(), p.getName(), p.getDescription(), p.getCategory(), p.getMaterials(),
				p.getManufacturingProcess(), p.getStatus(), p.getPublishedAt(), p.getSale(), p.getWorkshop(), images(p),
				coverUrl(p), coverSizes(p), p.getSustainability(), ProductRules.publishProblems(p, shipsAbroad), p.getHiddenAt(),
				p.getHiddenReason(), p.getCreatedAt(), p.getUpdatedAt());
	}

	public ProductViews.StaffProduct staff(Product p) {
		ArtisanRef artisan = artisanRefs(List.of(p.getArtisanId())).get(p.getArtisanId());
		return new ProductViews.StaffProduct(p.getId(), p.getName(), p.getDescription(), p.getCategory(), p.getMaterials(),
				p.getManufacturingProcess(), p.getStatus(), p.getPublishedAt(), p.isPublic(), p.isArtisanEnabled(),
				p.getHiddenAt(), p.getHiddenReason(), p.getHiddenBy(), p.getSale(), p.getWorkshop(), images(p),
				coverUrl(p), coverSizes(p),
				p.getSustainability(), ProductRules.publishProblems(p, shipsAbroad(p)), artisan,
				p.getCreatedAt(), p.getUpdatedAt(), p.getDeletedAt());
	}

	public List<ProductViews.StaffProductRow> staffRows(List<Product> list) {
		Map<String, ArtisanRef> refs = artisanRefs(list.stream().map(Product::getArtisanId).toList());
		return list.stream()
			.map(p -> new ProductViews.StaffProductRow(p.getId(), p.getName(), p.getCategory(), p.getStatus(),
					p.getPublishedAt(), p.isPublic(), p.isArtisanEnabled(), p.getHiddenAt(), p.getHiddenReason(),
					p.getHiddenBy(), p.getSale(), p.getWorkshop(), coverUrl(p), coverSizes(p),
					refs.get(p.getArtisanId()), p.getCreatedAt(),
					p.getUpdatedAt()))
			.toList();
	}

	private List<ImageView> images(Product p) {
		return gallery.views(p.getImages());
	}

	public ProductViews.PublicProduct publicProduct(Product p) {
		RatedArtisanRef artisan = ratedArtisans(List.of(p.getArtisanId())).get(p.getArtisanId());
		return new ProductViews.PublicProduct(p.getId(), p.getName(), p.getDescription(), p.getCategory(),
				p.getMaterials(), p.getManufacturingProcess(), sale(p), workshop(p), images(p),
				coverUrl(p), coverSizes(p),
				p.getSustainability(), artisan, p.getPublishedAt());
	}

	public List<ProductViews.ProductCard> cards(List<Product> list) {
		Map<String, RatedArtisanRef> refs = ratedArtisans(list.stream().map(Product::getArtisanId).toList());
		return list.stream()
			.map(p -> new ProductViews.ProductCard(p.getId(), p.getName(), p.getCategory(), coverUrl(p),
					coverSizes(p), sale(p),
					workshop(p), p.getSustainability() == null ? null : p.getSustainability().computed().badge(),
					refs.get(p.getArtisanId()), p.getPublishedAt()))
			.toList();
	}

	private String coverUrl(Product p) {
		return gallery.coverUrl(p.getImages());
	}

	private ImageView.Sizes coverSizes(Product p) {
		return gallery.coverSizes(p.getImages());
	}

	private static PublicSale sale(Product p) {
		if (!p.isSaleEnabled()) {
			return null;
		}
		int stock = p.getSale().stock() == null ? 0 : p.getSale().stock();
		return new PublicSale(p.getSale().price(), p.getSale().currency(), stock, stock > 0);
	}

	private static PublicWorkshop workshop(Product p) {
		return p.isWorkshopEnabled() ? ProductViews.publicWorkshop(p.getWorkshop()) : null;
	}

	/** The short artisan block of the cards, by artisan id (also the cart's groups, 3.11). */
	public Map<String, ArtisanRef> artisanRefs(Collection<String> artisanIds) {
		return ratedArtisans(artisanIds).values().stream().collect(java.util.stream.Collectors.toMap(RatedArtisanRef::id,
				a -> new ArtisanRef(a.id(), a.firstName(), a.lastName(), a.city(), a.cooperativeName())));
	}

	private Map<String, RatedArtisanRef> ratedArtisans(Collection<String> artisanIds) {
		Map<String, Artisan> byId = artisans.findByIds(artisanIds);
		Map<String, User> people = users.findByIds(byId.values().stream().map(Artisan::getUserId).toList());
		Map<String, Cooperative> coops = cooperatives
			.findByIds(byId.values().stream().map(Artisan::getCooperativeId).filter(java.util.Objects::nonNull).toList());
		return byId.values().stream().collect(java.util.stream.Collectors.toMap(Artisan::getId, a -> {
			User u = people.get(a.getUserId());
			Cooperative c = a.getCooperativeId() == null ? null : coops.get(a.getCooperativeId());
			return new RatedArtisanRef(a.getId(), u == null ? null : u.getFirstName(), u == null ? null : u.getLastName(),
					a.getCity(), c == null ? null : c.getName(), a.getRatingAverage(), a.getRatingCount());
		}));
	}
}
