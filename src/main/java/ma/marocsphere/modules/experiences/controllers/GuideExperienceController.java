package ma.marocsphere.modules.experiences.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.core.images.ImageOrderRequest;
import ma.marocsphere.core.images.ImageView;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.experiences.dto.ExperienceRequest;
import ma.marocsphere.modules.experiences.dto.ExperienceViews;
import ma.marocsphere.modules.experiences.models.Experience;
import ma.marocsphere.modules.experiences.services.ExperienceImageService;
import ma.marocsphere.modules.experiences.services.ExperienceService;
import ma.marocsphere.modules.experiences.services.ExperienceViewer;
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

/** The guide's own experiences and their images (3.4, inventory #58, #62–#69). */
@RestController
@RequestMapping("/api/guide/experiences")
@PreAuthorize("hasRole('GUIDE')")
public class GuideExperienceController {

	private final ExperienceService experiences;
	private final ExperienceImageService images;
	private final ExperienceViewer viewer;

	public GuideExperienceController(ExperienceService experiences, ExperienceImageService images,
			ExperienceViewer viewer) {
		this.experiences = experiences;
		this.images = images;
		this.viewer = viewer;
	}

	@GetMapping
	public ApiResponse<List<ExperienceViews.OwnExperience>> list(@AuthenticationPrincipal Jwt jwt,
			@Valid PageQuery paging, @RequestParam(required = false) PublicationStatus status) {
		Page<Experience> page = experiences.ownPage(jwt.getSubject(), status,
				paging.pageable(Sort.by(Sort.Direction.DESC, "createdAt")));
		return ApiResponse.page(page.map(viewer::own).getContent(), PageMeta.from(page));
	}

	@PostMapping
	public ResponseEntity<ApiResponse<ExperienceViews.OwnExperience>> create(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody ExperienceRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ApiResponse.ok(viewer.own(experiences.create(jwt.getSubject(), body))));
	}

	@GetMapping("/{id}")
	public ApiResponse<ExperienceViews.OwnExperience> get(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(viewer.own(experiences.requireOwn(jwt.getSubject(), id)));
	}

	@PutMapping("/{id}")
	public ApiResponse<ExperienceViews.OwnExperience> update(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody ExperienceRequest body) {
		return ApiResponse.ok(viewer.own(experiences.update(jwt.getSubject(), id, body)));
	}

	@DeleteMapping("/{id}")
	public ApiResponse<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		experiences.delete(jwt.getSubject(), id);
		return ApiResponse.message("Experience deleted");
	}

	/** Inventory #64 (the legacy toggle) as two explicit routes, like products (D-53). */
	@PostMapping("/{id}/publish")
	public ApiResponse<ExperienceViews.OwnExperience> publish(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(viewer.own(experiences.publish(jwt.getSubject(), id)));
	}

	@PostMapping("/{id}/unpublish")
	public ApiResponse<ExperienceViews.OwnExperience> unpublish(@AuthenticationPrincipal Jwt jwt,
			@PathVariable String id) {
		return ApiResponse.ok(viewer.own(experiences.unpublish(jwt.getSubject(), id)));
	}

	// ── Images ───────────────────────────────────────────────────────────────

	@GetMapping("/{id}/images")
	public ApiResponse<List<ImageView>> images(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(images.list(jwt.getSubject(), id));
	}

	@PostMapping(path = "/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<ApiResponse<ImageView>> addImage(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@RequestPart("file") MultipartFile file, @RequestParam(defaultValue = "false") boolean cover) {
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(images.add(jwt.getSubject(), id, file, cover)));
	}

	@PutMapping("/{id}/images/order")
	public ApiResponse<List<ImageView>> reorder(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody ImageOrderRequest body) {
		return ApiResponse.ok(images.reorder(jwt.getSubject(), id, body.imageIds()));
	}

	@PutMapping(path = "/{id}/images/{imageId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ApiResponse<ImageView> replaceImage(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@PathVariable String imageId, @RequestPart("file") MultipartFile file) {
		return ApiResponse.ok(images.replace(jwt.getSubject(), id, imageId, file));
	}

	@DeleteMapping("/{id}/images/{imageId}")
	public ApiResponse<Void> deleteImage(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@PathVariable String imageId) {
		images.delete(jwt.getSubject(), id, imageId);
		return ApiResponse.message("Image deleted");
	}

	@PutMapping("/{id}/images/{imageId}/cover")
	public ApiResponse<List<ImageView>> cover(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@PathVariable String imageId) {
		return ApiResponse.ok(images.setCover(jwt.getSubject(), id, imageId));
	}
}
