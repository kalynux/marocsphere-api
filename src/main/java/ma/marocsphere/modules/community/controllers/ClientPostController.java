package ma.marocsphere.modules.community.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.core.images.ImageGallery;
import ma.marocsphere.core.images.ImageOrderRequest;
import ma.marocsphere.core.images.ImageView;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.community.dto.CommunityDtos;
import ma.marocsphere.modules.community.models.Post;
import ma.marocsphere.modules.community.models.PostTagType;
import ma.marocsphere.modules.community.services.PostService;
import ma.marocsphere.modules.community.services.PostViewer;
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

/** A traveller reads, likes and writes posts (P6.1, D-103). Writing needs a confirmed address. */
@RestController
@RequestMapping("/api/client/community/posts")
@PreAuthorize("hasRole('CLIENT')")
public class ClientPostController {

	public enum Scope {
		/** Everybody's posts. */
		ALL,
		/** Those of the groups they are in. */
		MY_GROUPS
	}

	private final PostService posts;
	private final PostViewer viewer;
	private final ImageGallery gallery;

	public ClientPostController(PostService posts, PostViewer viewer, ImageGallery gallery) {
		this.posts = posts;
		this.viewer = viewer;
		this.gallery = gallery;
	}

	/** The public list as this person sees it: with their likes, without the people they blocked. */
	@GetMapping
	public ApiResponse<List<CommunityDtos.PostView>> feed(@AuthenticationPrincipal Jwt jwt, @Valid PageQuery paging,
			@RequestParam(defaultValue = "ALL") Scope scope, @RequestParam(required = false) String groupId,
			@RequestParam(required = false) PostTagType tagType, @RequestParam(required = false) String tagId) {
		Page<Post> page = posts.feed(jwt.getSubject(),
				new PostService.Filter(groupId, tagType, tagId, scope == Scope.MY_GROUPS),
				paging.pageable(PublicCommunityController.NEWEST));
		return ApiResponse.page(viewer.views(jwt.getSubject(), page.getContent()), PageMeta.from(page));
	}

	@GetMapping("/{id}")
	public ApiResponse<CommunityDtos.PostView> get(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(viewer.view(jwt.getSubject(), posts.requireVisible(jwt.getSubject(), id)));
	}

	@PutMapping("/{id}/like")
	public ApiResponse<CommunityDtos.LikeView> like(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(new CommunityDtos.LikeView(true, posts.like(jwt.getSubject(), id).getLikeCount()));
	}

	@DeleteMapping("/{id}/like")
	public ApiResponse<CommunityDtos.LikeView> unlike(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(new CommunityDtos.LikeView(false, posts.unlike(jwt.getSubject(), id).getLikeCount()));
	}

	// ── Their own ────────────────────────────────────────────────────────────

	/** Drafts and hidden posts too, the last written first. {@code status}: both when absent. */
	@GetMapping("/mine")
	public ApiResponse<List<CommunityDtos.OwnPost>> mine(@AuthenticationPrincipal Jwt jwt, @Valid PageQuery paging,
			@RequestParam(required = false) PublicationStatus status) {
		Page<Post> page = posts.ownPage(jwt.getSubject(), status,
				paging.pageable(Sort.by(Sort.Direction.DESC, "createdAt", "_id")));
		return ApiResponse.page(viewer.owns(page.getContent()), PageMeta.from(page));
	}

	@GetMapping("/mine/{id}")
	public ApiResponse<CommunityDtos.OwnPost> mine(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(viewer.own(posts.requireOwn(jwt.getSubject(), id)));
	}

	/** A draft: the photos go up next, then it is published. */
	@PostMapping
	public ResponseEntity<ApiResponse<CommunityDtos.OwnPost>> create(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody CommunityDtos.PostRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ApiResponse.ok(viewer.own(posts.create(jwt.getSubject(), body))));
	}

	@PutMapping("/{id}")
	public ApiResponse<CommunityDtos.OwnPost> update(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody CommunityDtos.PostRequest body) {
		return ApiResponse.ok(viewer.own(posts.update(jwt.getSubject(), id, body)));
	}

	@PostMapping("/{id}/publish")
	public ApiResponse<CommunityDtos.OwnPost> publish(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(viewer.own(posts.publish(jwt.getSubject(), id)));
	}

	@DeleteMapping("/{id}")
	public ApiResponse<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		posts.delete(jwt.getSubject(), id);
		return ApiResponse.message("Post deleted");
	}

	// ── The photos of a draft ────────────────────────────────────────────────

	@PostMapping(path = "/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<ApiResponse<ImageView>> addImage(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@RequestPart("file") MultipartFile file) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ApiResponse.ok(gallery.view(posts.addImage(jwt.getSubject(), id, file))));
	}

	@PutMapping("/{id}/images/order")
	public ApiResponse<List<ImageView>> reorder(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody ImageOrderRequest body) {
		return ApiResponse.ok(gallery.views(posts.reorderImages(jwt.getSubject(), id, body.imageIds())));
	}

	@DeleteMapping("/{id}/images/{imageId}")
	public ApiResponse<Void> deleteImage(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@PathVariable String imageId) {
		posts.deleteImage(jwt.getSubject(), id, imageId);
		return ApiResponse.message("Image deleted");
	}
}
