package ma.marocsphere.modules.favorites.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.favorites.dto.FavoriteDtos;
import ma.marocsphere.modules.favorites.models.FavoriteType;
import ma.marocsphere.modules.favorites.services.FavoriteService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The client's favorites (3.6, inventory #70, #72, #73). */
@RestController
@RequestMapping("/api/client/favorites")
@PreAuthorize("hasRole('CLIENT')")
public class ClientFavoriteController {

	private final FavoriteService favorites;

	public ClientFavoriteController(FavoriteService favorites) {
		this.favorites = favorites;
	}

	/** Newest first; {@code itemType} narrows to one kind. */
	@GetMapping
	public ApiResponse<List<FavoriteDtos.FavoriteView>> list(@AuthenticationPrincipal Jwt jwt, @Valid PageQuery paging,
			@RequestParam(required = false) FavoriteType itemType) {
		Page<FavoriteDtos.FavoriteView> page = favorites.page(jwt.getSubject(), itemType,
				paging.pageable(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))));
		return ApiResponse.page(page.getContent(), PageMeta.from(page));
	}

	/** Every favorite id of one kind, to fill the hearts on a list. */
	@GetMapping("/ids")
	public ApiResponse<FavoriteDtos.Ids> ids(@AuthenticationPrincipal Jwt jwt, @RequestParam FavoriteType itemType) {
		return ApiResponse.ok(new FavoriteDtos.Ids(itemType, favorites.ids(jwt.getSubject(), itemType)));
	}

	/** 201 when added, 200 when it already was a favorite. */
	@PostMapping
	public ResponseEntity<ApiResponse<FavoriteDtos.FavoriteView>> add(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody FavoriteDtos.AddRequest body) {
		FavoriteService.Added added = favorites.add(jwt.getSubject(), body);
		return ResponseEntity.status(added.created() ? HttpStatus.CREATED : HttpStatus.OK)
			.body(ApiResponse.ok(added.favorite(), "Added to favorites"));
	}

	/** Removing what is not a favorite answers the same. */
	@DeleteMapping("/{itemType}/{itemId}")
	public ApiResponse<Void> remove(@AuthenticationPrincipal Jwt jwt, @PathVariable FavoriteType itemType,
			@PathVariable String itemId) {
		favorites.remove(jwt.getSubject(), itemType, itemId);
		return ApiResponse.message("Removed from favorites");
	}
}
