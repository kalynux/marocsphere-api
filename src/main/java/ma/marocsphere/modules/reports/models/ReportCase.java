package ma.marocsphere.modules.reports.models;

import java.time.Instant;
import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * Every report on one item until staff decide (P3.4, D-94); a report made later opens a new case. At most one is
 * open per item (unique index). It only changes through atomic updates ({@code ReportService},
 * {@code ReportCaseService}), so it has no {@code version}.
 */
@Document(Collections.REPORT_CASES)
public class ReportCase {

	/** Staff have enough to decide, and the document stays far below MongoDB's 16 MB. */
	public static final int MAX_REPORTS = 200;

	/** One person's report. No name here: it is read from the account (D-38). */
	public record Report(@Field(targetType = FieldType.OBJECT_ID) String reporterUserId, Role reporterRole,
			ReportReason reason, String note, Instant createdAt) {
	}

	/** The item's words when it was reported: its owner can change or delete them since. */
	public record Copy(String title, String text, Integer rating) {
	}

	/** {@code reason} as staff typed it. */
	public record Decision(ReportAction action, String reason, @Field(targetType = FieldType.OBJECT_ID) String byUserId,
			Instant at) {
	}

	@Id
	private String id;

	private ReportItemType itemType;

	@Field(targetType = FieldType.OBJECT_ID)
	private String itemId;

	/** Who made the item: the account a suspension is about. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String ownerUserId;

	/** MESSAGE: where it was sent. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String conversationId;

	/** True until staff decide, then absent. */
	private Boolean open;

	private Instant firstReportedAt;

	private Instant lastReportedAt;

	private int reportCount;

	private List<Report> reports;

	/** Each version of the item that was reported, once. */
	private List<Copy> copies;

	private Decision decision;

	/** When the copies, the notes and the reason were erased, twelve months after the decision. */
	private Instant erasedAt;

	public boolean isOpen() {
		return Boolean.TRUE.equals(open);
	}

	public String getId() {
		return id;
	}

	public ReportItemType getItemType() {
		return itemType;
	}

	public String getItemId() {
		return itemId;
	}

	public String getOwnerUserId() {
		return ownerUserId;
	}

	public String getConversationId() {
		return conversationId;
	}

	public Instant getFirstReportedAt() {
		return firstReportedAt;
	}

	public Instant getLastReportedAt() {
		return lastReportedAt;
	}

	public int getReportCount() {
		return reportCount;
	}

	public List<Report> getReports() {
		return reports == null ? List.of() : reports;
	}

	public List<Copy> getCopies() {
		return copies == null ? List.of() : copies;
	}

	public Decision getDecision() {
		return decision;
	}

	public Instant getErasedAt() {
		return erasedAt;
	}
}
