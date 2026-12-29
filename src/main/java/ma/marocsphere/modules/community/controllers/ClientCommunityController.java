package ma.marocsphere.modules.community.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.community.dto.CommunityDtos;
import ma.marocsphere.modules.community.services.BlockService;
import ma.marocsphere.modules.community.services.InterestGroupService;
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
import org.springframework.web.bind.annotation.RestController;

/** The groups a traveller is in, and the people they blocked (P6.1, D-103). */
@RestController
@RequestMapping("/api/client/community")
@PreAuthorize("hasRole('CLIENT')")
public class ClientCommunityController {

	private final InterestGroupService groups;
	private final BlockService blocks;

	public ClientCommunityController(InterestGroupService groups, BlockService blocks) {
		this.groups = groups;
		this.blocks = blocks;
	}

	/** {@code joined=true}: only the groups they are in. */
	@GetMapping("/groups")
	public ApiResponse<List<CommunityDtos.GroupView>> groups(@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "false") boolean joined) {
		return ApiResponse.ok(groups.open(jwt.getSubject(), joined));
	}

	/** By its id or its slug, here and below. */
	@GetMapping("/groups/{id}")
	public ApiResponse<CommunityDtos.GroupView> group(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(groups.view(jwt.getSubject(), groups.requireOpen(id)));
	}

	@PutMapping("/groups/{id}/membership")
	public ApiResponse<CommunityDtos.GroupView> join(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(groups.view(jwt.getSubject(), groups.join(jwt.getSubject(), id)));
	}

	@DeleteMapping("/groups/{id}/membership")
	public ApiResponse<CommunityDtos.GroupView> leave(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(groups.view(jwt.getSubject(), groups.leave(jwt.getSubject(), id)));
	}

	@GetMapping("/blocks")
	public ApiResponse<List<CommunityDtos.BlockView>> blocks(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(blocks.list(jwt.getSubject()));
	}

	/** Blocks the author of a post. */
	@PostMapping("/blocks")
	public ApiResponse<CommunityDtos.BlockView> block(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody CommunityDtos.BlockRequest body) {
		return ApiResponse.ok(blocks.block(jwt.getSubject(), body.postId()));
	}

	@DeleteMapping("/blocks/{id}")
	public ApiResponse<Void> unblock(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		blocks.unblock(jwt.getSubject(), id);
		return ApiResponse.message("Unblocked");
	}
}
