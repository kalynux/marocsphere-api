package ma.marocsphere.modules.catalog.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.catalog.dto.ImageOrderRequest;
import ma.marocsphere.modules.catalog.dto.ProductRequest;
import ma.marocsphere.modules.catalog.dto.ProductViews;
import ma.marocsphere.modules.catalog.dto.SustainabilityRequest;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.services.ProductImageService;
import ma.marocsphere.modules.catalog.services.ProductService;
import ma.marocsphere.modules.catalog.services.ProductViewer;
import ma.marocsphere.modules.catalog.services.SustainabilityService;
import ma.marocsphere.modules.catalog.sustainability.Sustainability;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** The artisan's own products, images and sustainability answers (3.3, inventory #88–#122, #160). */
@RestController
@RequestMapping("/api/artisan/products")
@PreAuthorize("hasRole('ARTISAN')")
public class ArtisanProductController {

	private final ProductService products;
	private final ProductImageService images;
	private final SustainabilityService sustainability;
	private final ProductViewer viewer;

	public ArtisanProductController(ProductService products, ProductImageService images,
			SustainabilityService sustainability, ProductViewer viewer) {
		this.products = products;
		this.images = images;
		this.sustainability = sustainability;
		this.viewer = viewer;
	}

	@GetMapping
	public ApiResponse<List<ProductViews.OwnProduct>> list(@AuthenticationPrincipal Jwt jwt, @Valid PageQuery paging,
			@RequestParam(required = false) PublicationStatus status) {
		Page<Product> page = products.ownPage(jwt.getSubject(), status,
				paging.pageable(Sort.by(Sort.Direction.DESC, "createdAt")));
		return ApiResponse.page(page.map(viewer::own).getContent(), PageMeta.from(page));
	}

	@PostMapping
	public ResponseEntity<ApiResponse<ProductViews.OwnProduct>> create(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody ProductRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(viewer.own(products.create(jwt.getSubject(), body))));
	}

	@GetMapping("/{id}")
	public ApiResponse<ProductViews.OwnProduct> get(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(viewer.own(products.requireOwn(jwt.getSubject(), id)));
	}

	@PutMapping("/{id}")
	public ApiResponse<ProductViews.OwnProduct> update(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody ProductRequest body) {
		return ApiResponse.ok(viewer.own(products.update(jwt.getSubject(), id, body)));
	}

	@DeleteMapping("/{id}")
	public ApiResponse<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		products.delete(jwt.getSubject(), id);
		return ApiResponse.message("Product deleted");
	}

	@PostMapping("/{id}/publish")
	public ApiResponse<ProductViews.OwnProduct> publish(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(viewer.own(products.publish(jwt.getSubject(), id)), "Product published");
	}

	@PostMapping("/{id}/unpublish")
	public ApiResponse<ProductViews.OwnProduct> unpublish(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(viewer.own(products.unpublish(jwt.getSubject(), id)), "Product unpublished");
	}

	@PutMapping("/{id}/sustainability")
	public ApiResponse<Sustainability> assess(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody SustainabilityRequest body) {
		return ApiResponse.ok(sustainability.assess(jwt.getSubject(), id, body));
	}

	// ── Images ───────────────────────────────────────────────────────────────

	@GetMapping("/{id}/images")
	public ApiResponse<List<ProductViews.Image>> images(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(images.list(jwt.getSubject(), id).stream().map(viewer::image).toList());
	}

	@PostMapping(path = "/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<ApiResponse<ProductViews.Image>> addImage(@AuthenticationPrincipal Jwt jwt,
			@PathVariable String id, @RequestPart("file") MultipartFile file,
			@RequestParam(defaultValue = "false") boolean cover) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ApiResponse.ok(viewer.image(images.add(jwt.getSubject(), id, file, cover))));
	}

	@PutMapping("/{id}/images/order")
	public ApiResponse<List<ProductViews.Image>> reorder(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody ImageOrderRequest body) {
		return ApiResponse.ok(images.reorder(jwt.getSubject(), id, body.imageIds()).stream().map(viewer::image).toList());
	}

	@PutMapping(path = "/{id}/images/{imageId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ApiResponse<ProductViews.Image> replaceImage(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@PathVariable String imageId, @RequestPart("file") MultipartFile file) {
		return ApiResponse.ok(viewer.image(images.replace(jwt.getSubject(), id, imageId, file)));
	}

	@DeleteMapping("/{id}/images/{imageId}")
	public ApiResponse<Void> deleteImage(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@PathVariable String imageId) {
		images.delete(jwt.getSubject(), id, imageId);
		return ApiResponse.message("Image deleted");
	}

	@PutMapping("/{id}/images/{imageId}/cover")
	public ApiResponse<List<ProductViews.Image>> cover(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@PathVariable String imageId) {
		return ApiResponse.ok(images.setCover(jwt.getSubject(), id, imageId).stream().map(viewer::image).toList());
	}
}
