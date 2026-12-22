package ma.marocsphere.modules.reviews.models;

import java.time.Instant;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * A user's review of MarocSphere itself (3.6): one per account, shown on the site once an admin
 * approves it. Editing it sends it back to moderation.
 */
@Document(Collections.PLATFORM_REVIEWS)
public class PlatformReview {

	public enum Status {
		PENDING, APPROVED, REJECTED
	}

	@Id
	private String id;

	@Version
	private Long version;

	@Field(targetType = FieldType.OBJECT_ID)
	private String userId;

	/** The author's role when they wrote it: "a client", "an artisan", "a guide" on the site. */
	private Role role;

	/** 1 to 5. */
	private int rating;

	private String comment;

	private Status status = Status.PENDING;

	private Instant moderatedAt;

	@Field(targetType = FieldType.OBJECT_ID)
	private String moderatedBy;

	/** Why it was rejected, for its author. */
	private String rejectionReason;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	public PlatformReview() {
	}

	public PlatformReview(String userId) {
		this.userId = userId;
	}

	/** New text: back to moderation. */
	public void write(Role role, int rating, String comment) {
		this.role = role;
		this.rating = rating;
		this.comment = comment;
		this.status = Status.PENDING;
		this.moderatedAt = null;
		this.moderatedBy = null;
		this.rejectionReason = null;
	}

	public void moderate(Status status, Instant at, String by, String rejectionReason) {
		this.status = status;
		this.moderatedAt = at;
		this.moderatedBy = by;
		this.rejectionReason = rejectionReason;
	}

	public String getId() {
		return id;
	}

	public Long getVersion() {
		return version;
	}

	public String getUserId() {
		return userId;
	}

	public Role getRole() {
		return role;
	}

	public int getRating() {
		return rating;
	}

	public String getComment() {
		return comment;
	}

	public Status getStatus() {
		return status;
	}

	public Instant getModeratedAt() {
		return moderatedAt;
	}

	public String getModeratedBy() {
		return moderatedBy;
	}

	public String getRejectionReason() {
		return rejectionReason;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
