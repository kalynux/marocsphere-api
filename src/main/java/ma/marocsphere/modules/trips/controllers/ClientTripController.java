package ma.marocsphere.modules.trips.controllers;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.trips.dto.TripDtos;
import ma.marocsphere.modules.trips.models.TripGroup;
import ma.marocsphere.modules.trips.models.TripProposal;
import ma.marocsphere.modules.trips.services.TripDiscussionService;
import ma.marocsphere.modules.trips.services.TripProposalService;
import ma.marocsphere.modules.trips.services.TripService;
import ma.marocsphere.modules.trips.services.TripViewer;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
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
import org.springframework.web.bind.annotation.RestController;

/** Travelling together, for a signed-in traveller: find, join, talk, choose the stops (D-212). */
@RestController
@RequestMapping("/api/client/community/trips")
@PreAuthorize("hasRole('CLIENT')")
public class ClientTripController {

	private final TripService trips;
	private final TripDiscussionService discussions;
	private final TripProposalService proposals;
	private final TripViewer viewer;

	public ClientTripController(TripService trips, TripDiscussionService discussions, TripProposalService proposals,
			TripViewer viewer) {
		this.trips = trips;
		this.discussions = discussions;
		this.proposals = proposals;
		this.viewer = viewer;
	}

	// ── Find and organise ────────────────────────────────────────────────────

	/** The public list, with who organises and where the reader stands, without the people they are blocked with. */
	@GetMapping
	public ApiResponse<List<TripDtos.TripView>> trips(@AuthenticationPrincipal Jwt jwt, @Valid PageQuery paging,
			@RequestParam(required = false) String city,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(required = false) String language, @RequestParam(required = false) String interestGroupId) {
		Page<TripGroup> page = trips.page(jwt.getSubject(),
				new TripService.Filter(city, from, to, language, interestGroupId), paging.pageable(TripService.SOONEST));
		return ApiResponse.page(viewer.views(jwt.getSubject(), page.getContent()), PageMeta.from(page));
	}

	/** Those they organise, are in, asked for or are invited to, the ended ones too. */
	@GetMapping("/mine")
	public ApiResponse<List<TripDtos.TripView>> mine(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(viewer.views(jwt.getSubject(), trips.mine(jwt.getSubject())));
	}

	@PostMapping
	public ResponseEntity<ApiResponse<TripDtos.TripView>> create(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody TripDtos.TripRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ApiResponse.ok(viewer.view(jwt.getSubject(), trips.create(jwt.getSubject(), body))));
	}

	@GetMapping("/{id}")
	public ApiResponse<TripDtos.TripView> trip(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(viewer.view(jwt.getSubject(), trips.requireVisible(jwt.getSubject(), id)));
	}

	@PutMapping("/{id}")
	public ApiResponse<TripDtos.TripView> update(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody TripDtos.TripRequest body) {
		return ApiResponse.ok(viewer.view(jwt.getSubject(), trips.update(jwt.getSubject(), id, body)));
	}

	@PostMapping("/{id}/close")
	public ApiResponse<TripDtos.TripView> close(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(viewer.view(jwt.getSubject(), trips.close(jwt.getSubject(), id)), "Group closed");
	}

	// ── Join and leave ───────────────────────────────────────────────────────

	@PostMapping("/{id}/requests")
	public ApiResponse<TripDtos.TripView> request(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody TripDtos.JoinRequest body) {
		trips.request(jwt.getSubject(), id, body);
		return ApiResponse.ok(viewer.view(jwt.getSubject(), trips.require(id)));
	}

	/** Their yes to support's invitation, and that they are 18 or older. */
	@PostMapping("/{id}/invitation/accept")
	public ApiResponse<TripDtos.TripView> acceptInvitation(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody TripDtos.JoinRequest body) {
		trips.acceptInvitation(jwt.getSubject(), id);
		return ApiResponse.ok(viewer.view(jwt.getSubject(), trips.require(id)));
	}

	/** The reader still comes, after the city or the dates changed. */
	@PostMapping("/{id}/change/accept")
	public ApiResponse<TripDtos.TripView> acceptChange(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		trips.acceptChange(jwt.getSubject(), id);
		return ApiResponse.ok(viewer.view(jwt.getSubject(), trips.require(id)));
	}

	/** The organiser gives the group to another member, for example before leaving it. */
	@PostMapping("/{id}/members/{memberId}/organiser")
	public ApiResponse<List<TripDtos.MemberView>> give(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@PathVariable String memberId) {
		trips.give(jwt.getSubject(), id, memberId);
		return members(jwt, id);
	}

	/** Leaves the group, takes the request back or refuses the invitation. */
	@DeleteMapping("/{id}/membership")
	public ApiResponse<Void> leave(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		trips.leave(jwt.getSubject(), id);
		return ApiResponse.message("You are not in this group");
	}

	@GetMapping("/{id}/members")
	public ApiResponse<List<TripDtos.MemberView>> members(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(viewer.members(jwt.getSubject(), trips.members(jwt.getSubject(), id)));
	}

	@PostMapping("/{id}/members/{memberId}/accept")
	public ApiResponse<List<TripDtos.MemberView>> accept(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@PathVariable String memberId) {
		trips.accept(jwt.getSubject(), id, memberId);
		return members(jwt, id);
	}

	@PostMapping("/{id}/members/{memberId}/decline")
	public ApiResponse<List<TripDtos.MemberView>> decline(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@PathVariable String memberId) {
		trips.decline(jwt.getSubject(), id, memberId);
		return members(jwt, id);
	}

	@DeleteMapping("/{id}/members/{memberId}")
	public ApiResponse<List<TripDtos.MemberView>> remove(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@PathVariable String memberId) {
		trips.remove(jwt.getSubject(), id, memberId);
		return members(jwt, id);
	}

	/** They no longer read what this person writes, here and in the community. The person is not told. */
	@PostMapping("/{id}/members/{memberId}/block")
	public ApiResponse<Void> block(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@PathVariable String memberId) {
		trips.block(jwt.getSubject(), id, memberId);
		return ApiResponse.message("Person blocked");
	}

	// ── Talk ─────────────────────────────────────────────────────────────────

	/** Oldest first. {@code after}: what came since that message. */
	@GetMapping("/{id}/messages")
	public ApiResponse<List<TripDtos.MessageView>> messages(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@RequestParam(required = false) String before, @RequestParam(required = false) String after,
			@RequestParam(required = false) Integer limit) {
		return ApiResponse
			.ok(viewer.messages(jwt.getSubject(), discussions.page(jwt.getSubject(), id, before, after, limit)));
	}

	@PostMapping("/{id}/messages")
	public ResponseEntity<ApiResponse<TripDtos.MessageView>> send(@AuthenticationPrincipal Jwt jwt,
			@PathVariable String id, @Valid @RequestBody TripDtos.MessageRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ApiResponse.ok(viewer
				.messages(jwt.getSubject(), List.of(discussions.send(jwt.getSubject(), id, body.body())))
				.getFirst()));
	}

	// ── Choose the stops and the guide ───────────────────────────────────────

	@GetMapping("/{id}/proposals")
	public ApiResponse<List<TripDtos.ProposalView>> proposals(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(viewer.proposals(jwt.getSubject(), proposals.list(jwt.getSubject(), id)));
	}

	@PostMapping("/{id}/proposals")
	public ResponseEntity<ApiResponse<TripDtos.ProposalView>> propose(@AuthenticationPrincipal Jwt jwt,
			@PathVariable String id, @Valid @RequestBody TripDtos.ProposalRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ApiResponse.ok(one(jwt, proposals.propose(jwt.getSubject(), id, body))));
	}

	@DeleteMapping("/{id}/proposals/{proposalId}")
	public ApiResponse<Void> deleteProposal(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@PathVariable String proposalId) {
		proposals.delete(jwt.getSubject(), id, proposalId);
		return ApiResponse.message("Proposal deleted");
	}

	@PutMapping("/{id}/proposals/{proposalId}/vote")
	public ApiResponse<TripDtos.ProposalView> vote(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@PathVariable String proposalId) {
		return ApiResponse.ok(one(jwt, proposals.vote(jwt.getSubject(), id, proposalId, true)));
	}

	@DeleteMapping("/{id}/proposals/{proposalId}/vote")
	public ApiResponse<TripDtos.ProposalView> unvote(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@PathVariable String proposalId) {
		return ApiResponse.ok(one(jwt, proposals.vote(jwt.getSubject(), id, proposalId, false)));
	}

	/** The organiser's choice: what is kept is the itinerary of the group. */
	@PutMapping("/{id}/proposals/{proposalId}/kept")
	public ApiResponse<TripDtos.ProposalView> keep(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@PathVariable String proposalId, @Valid @RequestBody TripDtos.KeepRequest body) {
		return ApiResponse.ok(one(jwt, proposals.keep(jwt.getSubject(), id, proposalId, body.kept())));
	}

	/** Writes what was kept in the reader's own trips. */
	@PostMapping("/{id}/itinerary")
	public ResponseEntity<ApiResponse<TripDtos.Copied>> copy(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ApiResponse.ok(new TripDtos.Copied(proposals.copy(jwt.getSubject(), id).getId())));
	}

	private TripDtos.ProposalView one(Jwt jwt, TripProposal p) {
		return viewer.proposals(jwt.getSubject(), List.of(p)).getFirst();
	}
}
