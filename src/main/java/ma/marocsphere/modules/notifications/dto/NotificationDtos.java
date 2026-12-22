package ma.marocsphere.modules.notifications.dto;

import java.time.Instant;
import java.util.Map;

import ma.marocsphere.modules.notifications.models.Notification;
import ma.marocsphere.modules.notifications.models.NotificationCategory;
import ma.marocsphere.modules.notifications.models.NotificationKind;

/** What the notification endpoints answer (3.6). */
public final class NotificationDtos {

	private NotificationDtos() {
	}

	public record View(String id, NotificationKind kind, NotificationCategory category, String title, String message,
			Map<String, Object> data, String refType, String refId, boolean read, Instant readAt, Instant createdAt) {

		public static View of(Notification n) {
			return new View(n.getId(), n.getKind(), n.getCategory(), n.getTitle(), n.getMessage(), n.getData(),
					n.getRefType(), n.getRefId(), n.getReadAt() != null, n.getReadAt(), n.getCreatedAt());
		}
	}

	public record Count(long count) {
	}

	public record Updated(long updated) {
	}
}
