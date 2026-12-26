package ma.marocsphere.modules.catalog.controllers;

import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.common.HideListingRequest;
import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.catalog.dto.ProductViews;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.models.ProductCategory;
import ma.marocsphere.modules.catalog.services.ProductService;
import ma.marocsphere.modules.catalog.services.ProductViewer;
import ma.marocsphere.modules.staff.services.StaffAccess;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Every product, for moderation (P1.9, D-80): staff see them all, hide one with a reason, show it again. */
@RestController
@RequestMapping("/api/admin/products")
@StaffOnly
public class AdminProductController {

	private final ProductService products;
	private final ProductViewer viewer;
	private final StaffAccess staff;

	public AdminProductController(ProductService products, ProductViewer viewer, StaffAccess staff) {
		this.products = products;
		this.viewer = viewer;
		this.staff = staff;
	}

	/** Newest first, drafts included, deleted ones left out. {@code hidden}: both when absent. */
	@RequiresPermission(Permission.CATALOG_VIEW)
	@GetMapping
	public ApiResponse<List<ProductViews.StaffProductRow>> list(@Valid PageQuery paging,
			@RequestParam(required = false) PublicationStatus status, @RequestParam(required = false) String artisanId,
			@RequestParam(required = false) ProductCategory category, @RequestParam(required = false) String q,
			@RequestParam(required = false) Boolean hidden) {
		Page<Product> page = products.staffPage(new ProductService.StaffFilter(status, artisanId, category, q, hidden),
				paging.pageable(Sort.by(Sort.Direction.DESC, "createdAt", "_id")));
		return ApiResponse.page(viewer.staffRows(page.getContent()), PageMeta.from(page));
	}

	/** Deleted ones too. */
	@RequiresPermission(Permission.CATALOG_VIEW)
	@GetMapping("/{id}")
	public ApiResponse<ProductViews.StaffProduct> get(@PathVariable String id) {
		return ApiResponse.ok(viewer.staff(products.require(id)));
	}

	@RequiresPermission(Permission.CATALOG_MODERATE)
	@PostMapping("/{id}/hide")
	public ApiResponse<ProductViews.StaffProduct> hide(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody HideListingRequest body) {
		Product product = products.hide(jwt.getSubject(), id, body.reason());
		staff.note("product", Map.of("name", product.getName(), "reason", product.getHiddenReason()));
		return ApiResponse.ok(viewer.staff(product), "Product hidden");
	}

	@RequiresPermission(Permission.CATALOG_MODERATE)
	@PostMapping("/{id}/unhide")
	public ApiResponse<ProductViews.StaffProduct> unhide(@PathVariable String id) {
		Product product = products.unhide(id);
		staff.note("product", Map.of("name", product.getName()));
		return ApiResponse.ok(viewer.staff(product), "Product shown again");
	}
}
