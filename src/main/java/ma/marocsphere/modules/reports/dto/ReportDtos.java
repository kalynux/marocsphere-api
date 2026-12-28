package ma.marocsphere.modules.reports.dto;

import java.time.Instant;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.reports.models.ReportAction;
import ma.marocsphere.modules.reports.models.ReportItemType;
import ma.marocsphere.modules.reports.models.ReportReason;
import ma.marocsphere.modules.users.models.UserStatus;

/** What the report endpoints read and answer (P3.4). */
public final class ReportDtos {

	private ReportDtos() {
	}

	// ── Requests ─────────────────────────────────────────────────────────────

	/** {@code note} is required with {@code OTHER}. */
	public record NewReport(
			@NotNull(message = "itemType is required") ReportItemType itemType,
			@NotBlank(message = "itemId is required") String itemId,
			@NotNull(message = "reason is required") ReportReason reason,
			@Size(max = 1000, message = "note has at most 1000 characters") String note) {
	}

	/** Dismissing and suspending: the reason is for staff, and may be left out. */
	public record DecisionRequest(@Size(max = 500, message = "reason has at most 500 characters") String reason) {
	}

	/** Hiding: the author of the item reads the reason. */
	public record HideRequest(
			@NotBlank(message = "Say why: the author reads it")
			@Size(max = 500, message = "reason has at most 500 characters") String reason) {
	}

	// ── Views ────────────────────────────────────────────────────────────────

	/** Their own report, as sent. */
	public record ReportView(ReportItemType itemType, String itemId, ReportReason reason, String note,
			Instant createdAt) {
	}

	/** {@code name} is null once the account is closed. */
	public record OwnerRef(String userId, Role role, String name, UserStatus status) {
	}

	/** {@code profileId}: what the account pages of clients, artisans and guides are opened with. */
	public record Owner(String userId, Role role, String profileId, String name, String email, UserStatus status) {
	}

	public record Reporter(String userId, Role role, String name, String email) {
	}

	public record DecisionView(ReportAction action, String reason, String byUserId, Instant at) {
	}

	/** One line of the queue. {@code title}: products and experiences only. */
	public record CaseRow(String id, ReportItemType itemType, String itemId, String title, OwnerRef owner,
			int reportCount, List<ReportReason> reasons, Instant firstReportedAt, Instant lastReportedAt, boolean open,
			DecisionView decision) {
	}

	public record CopyView(String title, String text, Integer rating) {
	}

	/** {@code note} is null when there was none, or once erased. */
	public record ReportLine(Reporter reporter, ReportReason reason, String note, Instant createdAt) {
	}

	/** Where the item stands now. */
	public enum ItemState {
		/** Visitors see it. */
		ON_SITE,
		/** Not published, or its artisan or guide is not on the marketplace. */
		OFF_SITE,
		/** Staff hid it. */
		HIDDEN,
		/** Its owner deleted it. */
		DELETED
	}

	/**
	 * {@code itemState} is null for a message. {@code textWithheld}: this is a private message, and the reader may
	 * not see it (REPORTED_CONVERSATIONS_VIEW).
	 */
	public record CaseView(String id, ReportItemType itemType, String itemId, ItemState itemState, Owner owner,
			List<CopyView> copies, boolean textWithheld, int reportCount, List<ReportLine> reports,
			Instant firstReportedAt, Instant lastReportedAt, boolean open, DecisionView decision, Instant erasedAt) {
	}

	/** {@code reported}: the message this case is about. */
	public record CaseMessage(String id, Role senderRole, String senderUserId, String senderName, String body,
			boolean reported, Instant createdAt) {
	}
}
