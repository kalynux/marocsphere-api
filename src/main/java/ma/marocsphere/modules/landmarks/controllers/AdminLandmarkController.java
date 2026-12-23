package ma.marocsphere.modules.landmarks.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.landmarks.dto.LandmarkDtos;
import ma.marocsphere.modules.landmarks.models.Landmark;
import ma.marocsphere.modules.landmarks.models.LandmarkCategory;
import ma.marocsphere.modules.landmarks.services.LandmarkService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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

/** {@code /api/admin/landmarks} (inventory #95, #97–#100). Each route's permission: docs/ADMIN-PERMISSIONS.md. */
@RestController
@RequestMapping("/api/admin/landmarks")
@StaffOnly
public class AdminLandmarkController {

	private final LandmarkService landmarks;

	public AdminLandmarkController(LandmarkService landmarks) {
		this.landmarks = landmarks;
	}

	@RequiresPermission(Permission.LANDMARKS_VIEW)
	@GetMapping
	public ApiResponse<List<LandmarkDtos.LandmarkView>> list(@Valid PageQuery paging,
			@RequestParam(required = false) String q, @RequestParam(required = false) LandmarkCategory category,
			@RequestParam(required = false) String zone, @RequestParam(required = false) Boolean unesco,
			@RequestParam(required = false) String sort) {
		boolean byRelevance = LandmarkParams.byRelevance(q, sort);
		Page<Landmark> page = landmarks.page(LandmarkParams.filter(q, category, zone, unesco, null, null),
				paging.pageable(byRelevance ? Sort.unsorted() : LandmarkParams.sortOf(sort)), byRelevance);
		return ApiResponse.page(page.getContent().stream().map(LandmarkDtos.LandmarkView::of).toList(),
				PageMeta.from(page));
	}

	@RequiresPermission(Permission.LANDMARKS_VIEW)
	@GetMapping("/{id}")
	public ApiResponse<LandmarkDtos.LandmarkView> get(@PathVariable String id) {
		return ApiResponse.ok(LandmarkDtos.LandmarkView.of(landmarks.require(id)));
	}

	@RequiresPermission(Permission.LANDMARKS_EDIT)
	@PostMapping
	public ResponseEntity<ApiResponse<LandmarkDtos.LandmarkView>> create(@Valid @RequestBody LandmarkDtos.Request body) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ApiResponse.ok(LandmarkDtos.LandmarkView.of(landmarks.create(body))));
	}

	/** Replaces every field. */
	@RequiresPermission(Permission.LANDMARKS_EDIT)
	@PutMapping("/{id}")
	public ApiResponse<LandmarkDtos.LandmarkView> update(@PathVariable String id,
			@Valid @RequestBody LandmarkDtos.Request body) {
		return ApiResponse.ok(LandmarkDtos.LandmarkView.of(landmarks.update(id, body)));
	}

	@RequiresPermission(Permission.LANDMARKS_EDIT)
	@DeleteMapping("/{id}")
	public ApiResponse<Void> delete(@PathVariable String id) {
		landmarks.delete(id);
		return ApiResponse.message("Landmark deleted");
	}

	/** Multipart field {@code file}. All or nothing: a wrong line refuses the file (D-60). */
	@RequiresPermission(Permission.LANDMARKS_IMPORT)
	@PostMapping(path = "/import-csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ApiResponse<LandmarkDtos.ImportResult> importCsv(@RequestPart("file") MultipartFile file) {
		LandmarkDtos.ImportResult result = landmarks.importCsv(file);
		return ApiResponse.ok(result, result.created() + " created, " + result.updated() + " updated, "
				+ result.unchanged() + " unchanged");
	}
}
