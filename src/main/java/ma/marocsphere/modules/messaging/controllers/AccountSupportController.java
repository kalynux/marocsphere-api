package ma.marocsphere.modules.messaging.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.messaging.dto.MessagingDtos;
import ma.marocsphere.modules.messaging.models.Side;
import ma.marocsphere.modules.messaging.services.ConversationViewer;
import ma.marocsphere.modules.messaging.services.DirectConversationService;
import ma.marocsphere.modules.messaging.services.SupportConversationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * A client's, artisan's or guide's conversation with support (3.7, inventory #166, #168, #169).
 * One open at a time; once support closes it, {@code POST} opens a new one.
 */
@RestController
@RequestMapping("/api/account/support/conversations")
@PreAuthorize("isAuthenticated()")
public class AccountSupportController {

	private final SupportConversationService support;
	private final ConversationViewer viewer;

	public AccountSupportController(SupportConversationService support, ConversationViewer viewer) {
		this.support = support;
		this.viewer = viewer;
	}

	/** My open conversation with support: 201 when started, 200 when found. */
	@PostMapping
	public ResponseEntity<ApiResponse<MessagingDtos.ConversationView>> open(@AuthenticationPrincipal Jwt jwt) {
		DirectConversationService.Opened opened = support.open(jwt.getSubject());
		return ResponseEntity.status(opened.created() ? HttpStatus.CREATED : HttpStatus.OK)
			.body(ApiResponse.ok(viewer.conversation(opened.conversation(), Side.REQUESTER)));
	}

	@GetMapping("/{id}")
	public ApiResponse<MessagingDtos.ConversationView> get(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(viewer.conversation(support.requesterConversation(jwt.getSubject(), id), Side.REQUESTER));
	}

	/** Oldest first; {@code after} to poll, {@code before} to scroll back. Marks the conversation read. */
	@GetMapping("/{id}/messages")
	public ApiResponse<List<MessagingDtos.MessageView>> messages(@AuthenticationPrincipal Jwt jwt,
			@PathVariable String id, @RequestParam(required = false) String before,
			@RequestParam(required = false) String after, @RequestParam(required = false) Integer limit) {
		return ApiResponse.ok(viewer.messages(support.requesterRead(jwt.getSubject(), id, before, after, limit),
				Side.REQUESTER));
	}

	@PostMapping("/{id}/messages")
	public ResponseEntity<ApiResponse<MessagingDtos.MessageView>> send(@AuthenticationPrincipal Jwt jwt,
			@PathVariable String id, @Valid @RequestBody MessagingDtos.Send body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(viewer.message(
				support.requesterSend(jwt.getSubject(), id, body.body()), Side.REQUESTER)));
	}
}
