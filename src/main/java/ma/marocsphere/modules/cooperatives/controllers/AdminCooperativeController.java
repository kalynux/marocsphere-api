package ma.marocsphere.modules.cooperatives.controllers;

import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.cooperatives.dto.CooperativeRequest;
import ma.marocsphere.modules.cooperatives.dto.CooperativeResponse;
import ma.marocsphere.modules.cooperatives.dto.MergeCooperativeRequest;
import ma.marocsphere.modules.cooperatives.models.Cooperative;
import ma.marocsphere.modules.cooperatives.services.CooperativeService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /api/admin/cooperatives}: the list admins keep clean (D-37). Each route's permission:
 * docs/ADMIN-PERMISSIONS.md.
 */
@RestController
@RequestMapping("/api/admin/cooperatives")
@StaffOnly
public class AdminCooperativeController {

	private final CooperativeService cooperatives;

	public AdminCooperativeController(CooperativeService cooperatives) {
		this.cooperatives = cooperatives;
	}

	@RequiresPermission(Permission.COOPERATIVES_VIEW)
	@GetMapping
	public ApiResponse<List<CooperativeResponse>> list(@Valid PageQuery paging, @RequestParam(required = false) String q) {
		Page<Cooperative> page = cooperatives.page(q, paging.pageable(Sort.by("nameKey")));
		Map<String, Long> counts = cooperatives.artisanCounts(page.map(Cooperative::getId).getContent());
		return ApiResponse.page(
				page.getContent().stream().map(c -> CooperativeResponse.of(c, counts.getOrDefault(c.getId(), 0L))).toList(),
				PageMeta.from(page));
	}

	@RequiresPermission(Permission.COOPERATIVES_EDIT)
	@PostMapping
	public ResponseEntity<ApiResponse<CooperativeResponse>> create(@Valid @RequestBody CooperativeRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(CooperativeResponse.of(cooperatives.create(body), 0)));
	}

	@RequiresPermission(Permission.COOPERATIVES_EDIT)
	@PutMapping("/{id}")
	public ApiResponse<CooperativeResponse> update(@PathVariable String id, @Valid @RequestBody CooperativeRequest body) {
		return ApiResponse.ok(view(cooperatives.update(id, body)));
	}

	/** 409 COOPERATIVE_IN_USE while artisans belong to it. */
	@RequiresPermission(Permission.COOPERATIVES_EDIT)
	@DeleteMapping("/{id}")
	public ApiResponse<Void> delete(@PathVariable String id) {
		cooperatives.delete(id);
		return ApiResponse.message("Cooperative deleted");
	}

	/** Moves this cooperative's artisans to {@code intoId}, then deletes it. Returns the one that stays. */
	@RequiresPermission(Permission.COOPERATIVES_EDIT)
	@PostMapping("/{id}/merge")
	public ApiResponse<CooperativeResponse> merge(@PathVariable String id, @Valid @RequestBody MergeCooperativeRequest body) {
		return ApiResponse.ok(view(cooperatives.merge(id, body.intoId())), "Cooperatives merged");
	}

	private CooperativeResponse view(Cooperative c) {
		return CooperativeResponse.of(c, cooperatives.artisanCounts(List.of(c.getId())).getOrDefault(c.getId(), 0L));
	}
}
