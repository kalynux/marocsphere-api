package ma.marocsphere.modules.trips.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/** A message of a travel group, read by its members only (D-212). */
@Document(Collections.TRIP_MESSAGES)
public class TripMessage {

	@Id
	private String id;

	@Field(targetType = FieldType.OBJECT_ID)
	private String tripId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String memberId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String senderUserId;

	private String body;

	private Instant createdAt;

	/** Hidden by staff after a report: its members read that it was. */
	private Instant hiddenAt;

	private String hiddenReason;

	@Field(targetType = FieldType.OBJECT_ID)
	private String hiddenBy;

	public TripMessage() {
	}

	public TripMessage(String tripId, String memberId, String senderUserId, String body, Instant createdAt) {
		this.tripId = tripId;
		this.memberId = memberId;
		this.senderUserId = senderUserId;
		this.body = body;
		this.createdAt = createdAt;
	}

	public String getId() {
		return id;
	}

	public String getTripId() {
		return tripId;
	}

	public String getMemberId() {
		return memberId;
	}

	public String getSenderUserId() {
		return senderUserId;
	}

	public String getBody() {
		return body;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public boolean isHidden() {
		return hiddenAt != null;
	}

	public String getHiddenReason() {
		return hiddenReason;
	}

	public String getHiddenBy() {
		return hiddenBy;
	}
}
