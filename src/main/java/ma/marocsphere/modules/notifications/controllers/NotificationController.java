package ma.marocsphere.modules.notifications.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.notifications.dto.NotificationDtos;
import ma.marocsphere.modules.notifications.models.Notification;
import ma.marocsphere.modules.notifications.services.NotificationService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in user's notifications, whatever their role (3.6, inventory #106–#110). */
@RestController
@RequestMapping("/api/account/notifications")
@PreAuthorize("isAuthenticated()")
public class NotificationController {

	private final NotificationService notifications;

	public NotificationController(NotificationService notifications) {
		this.notifications = notifications;
	}

	/** Newest first; {@code unread=true} for the unread ones only. */
	@GetMapping
	public ApiResponse<List<NotificationDtos.View>> list(@AuthenticationPrincipal Jwt jwt, @Valid PageQuery paging,
			@RequestParam(defaultValue = "false") boolean unread) {
		Page<Notification> page = notifications.page(jwt.getSubject(), unread,
				paging.pageable(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))));
		return ApiResponse.page(page.getContent().stream().map(NotificationDtos.View::of).toList(), PageMeta.from(page));
	}

	/** For the bell: cheap enough to poll. */
	@GetMapping("/unread-count")
	public ApiResponse<NotificationDtos.Count> unreadCount(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(new NotificationDtos.Count(notifications.unreadCount(jwt.getSubject())));
	}

	@PatchMapping("/{id}/read")
	public ApiResponse<NotificationDtos.View> read(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(NotificationDtos.View.of(notifications.markRead(jwt.getSubject(), id)));
	}

	@PatchMapping("/read-all")
	public ApiResponse<NotificationDtos.Updated> readAll(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(new NotificationDtos.Updated(notifications.markAllRead(jwt.getSubject())));
	}

	@DeleteMapping("/{id}")
	public ApiResponse<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		notifications.delete(jwt.getSubject(), id);
		return ApiResponse.message("Notification deleted");
	}
}
