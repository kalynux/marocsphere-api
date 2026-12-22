package ma.marocsphere.modules.users.dto;

import jakarta.validation.constraints.Size;

/** {@code POST /api/admin/{clients|artisans|guides}/{id}/suspend}. The reason is for the admins. */
public record SuspendRequest(@Size(max = 500, message = "Reason is too long") String reason) {
}
