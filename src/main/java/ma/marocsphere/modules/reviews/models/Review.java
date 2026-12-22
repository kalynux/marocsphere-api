package ma.marocsphere.modules.reviews.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.bookings.models.ProviderType;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * A client's review of an artisan or a guide (3.6, D-56): one per client and provider, which the
 * client can edit. Only a client with a completed booking of that provider can write one. A
 * review an admin hid ({@code hiddenAt}) is not shown and does not count in the rating.
 */
@Document(Collections.REVIEWS)
public class Review {

	@Id
	private String id;

	@Version
	private Long version;

	@Field(targetType = FieldType.OBJECT_ID)
	private String clientId;

	/** The author's account: their name is shown as "first name + initial". */
	@Field(targetType = FieldType.OBJECT_ID)
	private String clientUserId;

	private ProviderType targetType;

	/** The artisan's or guide's profile id. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String targetId;

	/** The artisan's or guide's account, for their name and their notification. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String targetUserId;

	/** 1 to 5. */
	private int rating;

	private String comment;

	private Instant hiddenAt;

	private String hiddenReason;

	/** The admin who hid it. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String hiddenBy;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	public Review() {
	}

	public Review(String clientId, String clientUserId, ProviderType targetType, String targetId, String targetUserId) {
		this.clientId = clientId;
		this.clientUserId = clientUserId;
		this.targetType = targetType;
		this.targetId = targetId;
		this.targetUserId = targetUserId;
	}

	public boolean isHidden() {
		return hiddenAt != null;
	}

	public String getId() {
		return id;
	}

	public Long getVersion() {
		return version;
	}

	public String getClientId() {
		return clientId;
	}

	public String getClientUserId() {
		return clientUserId;
	}

	public ProviderType getTargetType() {
		return targetType;
	}

	public String getTargetId() {
		return targetId;
	}

	public String getTargetUserId() {
		return targetUserId;
	}

	public int getRating() {
		return rating;
	}

	public void setRating(int rating) {
		this.rating = rating;
	}

	public String getComment() {
		return comment;
	}

	public void setComment(String comment) {
		this.comment = comment;
	}

	public Instant getHiddenAt() {
		return hiddenAt;
	}

	public String getHiddenReason() {
		return hiddenReason;
	}

	public String getHiddenBy() {
		return hiddenBy;
	}

	public void hide(Instant at, String reason, String by) {
		this.hiddenAt = at;
		this.hiddenReason = reason;
		this.hiddenBy = by;
	}

	public void unhide() {
		hide(null, null, null);
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
