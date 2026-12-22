package ma.marocsphere.modules.catalog.controllers;

import java.util.List;
import java.util.Locale;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.catalog.dto.ProductViews;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.models.ProductCategory;
import ma.marocsphere.modules.catalog.services.ProductService;
import ma.marocsphere.modules.catalog.services.ProductService.Offering;
import ma.marocsphere.modules.catalog.services.ProductService.PublicFilter;
import ma.marocsphere.modules.catalog.services.ProductViewer;
import ma.marocsphere.modules.catalog.services.SustainabilityService;
import ma.marocsphere.modules.catalog.sustainability.SustainabilitySummary;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The marketplace: published products of enabled artisans, without signing in (D-25). */
@RestController
public class PublicProductController {

	private final ProductService products;
	private final SustainabilityService sustainability;
	private final ProductViewer viewer;

	public PublicProductController(ProductService products, SustainabilityService sustainability, ProductViewer viewer) {
		this.products = products;
		this.sustainability = sustainability;
		this.viewer = viewer;
	}

	/**
	 * {@code sort}: {@code newest} (default), {@code price_asc}, {@code price_desc}, {@code rating}.
	 * With {@code q} and no {@code sort}, the best matches come first.
	 */
	@GetMapping("/api/public/products")
	public ApiResponse<List<ProductViews.ProductCard>> list(@Valid PageQuery paging,
			@RequestParam(required = false) String q, @RequestParam(required = false) ProductCategory category,
			@RequestParam(required = false) Offering offering, @RequestParam(required = false) Long minPrice,
			@RequestParam(required = false) Long maxPrice, @RequestParam(required = false) String sort) {
		boolean byRelevance = sort == null && q != null && !q.isBlank();
		Sort order = byRelevance ? Sort.unsorted() : sortOf(sort, offering);
		PublicFilter filter = new PublicFilter(q, category, null, offering, minPrice, maxPrice, isPriceSort(sort));
		Page<Product> page = products.publicPage(filter, paging.pageable(order), byRelevance);
		return ApiResponse.page(viewer.cards(page.getContent()), PageMeta.from(page));
	}

	@GetMapping("/api/public/products/{id}")
	public ApiResponse<ProductViews.PublicProduct> get(@PathVariable String id) {
		return ApiResponse.ok(viewer.publicProduct(products.publicProduct(id)));
	}

	/** Inventory #115 / #116: one artisan's published products, newest first. */
	@GetMapping("/api/public/artisans/{id}/products")
	public ApiResponse<List<ProductViews.ProductCard>> ofArtisan(@PathVariable String id, @Valid PageQuery paging,
			@RequestParam(required = false) String sort) {
		String artisanId = products.requirePublicArtisan(id).getId();
		Page<Product> page = products.publicPage(new PublicFilter(null, null, artisanId, null, null, null, isPriceSort(sort)),
				paging.pageable(sortOf(sort, null)), false);
		return ApiResponse.page(viewer.cards(page.getContent()), PageMeta.from(page));
	}

	/** Inventory #163. */
	@GetMapping("/api/public/artisans/{id}/sustainability")
	public ApiResponse<SustainabilitySummary> artisanSustainability(@PathVariable String id) {
		return ApiResponse.ok(sustainability.publicSummary(id));
	}

	static boolean isPriceSort(String sort) {
		return sort != null && sort.toLowerCase(Locale.ROOT).startsWith("price_");
	}

	static Sort sortOf(String sort, Offering offering) {
		String s = sort == null ? "newest" : sort.toLowerCase(Locale.ROOT);
		String price = ProductService.priceField(offering);
		return switch (s) {
			case "newest" -> Sort.by(Sort.Order.desc("publishedAt"), Sort.Order.desc("id"));
			case "price_asc" -> Sort.by(Sort.Order.asc(price), Sort.Order.desc("id"));
			case "price_desc" -> Sort.by(Sort.Order.desc(price), Sort.Order.desc("id"));
			case "rating" -> Sort.by(Sort.Order.desc("ratingAverage"), Sort.Order.desc("ratingCount"),
					Sort.Order.desc("id"));
			default -> throw UserService.invalidField("sort", "sort is newest, price_asc, price_desc or rating");
		};
	}
}
