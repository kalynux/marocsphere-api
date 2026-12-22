package ma.marocsphere.modules.artisans.controllers;

import java.util.List;
import java.util.Objects;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.artisans.dto.AdminArtisanRequests;
import ma.marocsphere.modules.artisans.dto.ArtisanResponse;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.users.dto.SuspendRequest;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** {@code /api/admin/artisans} (inventory #17, #19, #21, #22). ADMIN only, except the list. */
@RestController
@RequestMapping("/api/admin/artisans")
@PreAuthorize("hasRole('ADMIN')")
public class AdminArtisanController {

	private final ArtisanService artisans;
	private final UserService users;

	public AdminArtisanController(ArtisanService artisans, UserService users) {
		this.artisans = artisans;
		this.users = users;
	}

	@GetMapping
	@PreAuthorize("hasAnyRole('ADMIN', 'ADMIN_DATA')")
	public ApiResponse<List<ArtisanResponse>> list(@Valid PageQuery paging, @RequestParam(required = false) UserStatus status,
			@RequestParam(required = false) String q) {
		Page<ArtisanResponse> page = artisans.adminPage(status, q, paging.pageable(Sort.by(Sort.Direction.DESC, "createdAt")));
		return ApiResponse.page(page.getContent().stream().filter(Objects::nonNull).toList(), PageMeta.from(page));
	}

	@PostMapping
	public ResponseEntity<ApiResponse<ArtisanResponse>> create(@Valid @RequestBody AdminArtisanRequests.Create body) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ApiResponse.ok(artisans.adminCreate(body.account(), body.profile(), body.dmcId())));
	}

	@PutMapping("/{id}")
	public ApiResponse<ArtisanResponse> update(@PathVariable String id, @Valid @RequestBody AdminArtisanRequests.Update body) {
		return ApiResponse.ok(artisans.adminUpdate(id, body.account(), body.profile(), body.dmcId()));
	}

	/** Ends the artisan's sessions and hides them from the marketplace. */
	@PostMapping("/{id}/suspend")
	public ApiResponse<ArtisanResponse> suspend(@PathVariable String id, @Valid @RequestBody(required = false) SuspendRequest body) {
		Artisan artisan = artisans.require(id);
		users.suspend(artisan.getUserId(), body == null ? null : body.reason());
		return ApiResponse.ok(artisans.view(artisans.require(id)));
	}

	@PostMapping("/{id}/reactivate")
	public ApiResponse<ArtisanResponse> reactivate(@PathVariable String id) {
		users.reactivate(artisans.require(id).getUserId());
		return ApiResponse.ok(artisans.view(artisans.require(id)));
	}

	/** Closes and anonymises the account, keeps its records (D-38). */
	@DeleteMapping("/{id}")
	public ApiResponse<Void> close(@PathVariable String id) {
		users.closeAndAnonymise(artisans.require(id).getUserId());
		return ApiResponse.message("Account closed");
	}
}
