package ma.marocsphere.modules.trips.models;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.itineraries.models.StopKind;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * A stop a member proposes for the trip, on which the others vote (D-212): a place, an experience, an artisan, a
 * guide, or a free text. What the organiser keeps is the itinerary of the group.
 */
@Document(Collections.TRIP_PROPOSALS)
public class TripProposal {

	@Id
	private String id;

	@Field(targetType = FieldType.OBJECT_ID)
	private String tripId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String userId;

	/** From 1; null for the whole trip (a guide). */
	private Integer day;

	private StopKind kind;

	@Field(targetType = FieldType.OBJECT_ID)
	private String refId;

	private String title;

	private String note;

	/** Plain account ids. */
	private List<String> voterUserIds = new ArrayList<>();

	private boolean kept;

	private Instant createdAt;

	public TripProposal() {
	}

	public TripProposal(String tripId, String userId, Integer day, StopKind kind, String refId, String title,
			String note, Instant createdAt) {
		this.tripId = tripId;
		this.userId = userId;
		this.day = day;
		this.kind = kind;
		this.refId = refId;
		this.title = title;
		this.note = note;
		this.createdAt = createdAt;
		this.voterUserIds.add(userId);
	}

	public String getId() {
		return id;
	}

	public String getTripId() {
		return tripId;
	}

	public String getUserId() {
		return userId;
	}

	public Integer getDay() {
		return day;
	}

	public StopKind getKind() {
		return kind;
	}

	public String getRefId() {
		return refId;
	}

	public String getTitle() {
		return title;
	}

	public String getNote() {
		return note;
	}

	public List<String> getVoterUserIds() {
		return voterUserIds;
	}

	public boolean isKept() {
		return kept;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
