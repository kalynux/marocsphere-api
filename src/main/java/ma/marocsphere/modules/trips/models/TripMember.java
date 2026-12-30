package ma.marocsphere.modules.trips.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/** One person in one travel group, once (unique index). Its id stands for the person in the apps. */
@Document(Collections.TRIP_MEMBERS)
public class TripMember {

	@Id
	private String id;

	@Field(targetType = FieldType.OBJECT_ID)
	private String tripId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String userId;

	private TripMemberStatus status;

	private boolean organiser;

	/** What they wrote to the organiser when they asked. */
	private String note;

	/** When they said that they are 18 or older. */
	private Instant adultConfirmedAt;

	/** Messages they have not read. */
	private int unread;

	/** The city or the dates changed since they joined, and they have not said that they still come. */
	private boolean changeToAccept;

	/** The last change of {@code status}. */
	private Instant statusAt;

	@CreatedDate
	private Instant createdAt;

	public TripMember() {
	}

	public TripMember(String tripId, String userId, TripMemberStatus status, boolean organiser, String note,
			Instant adultConfirmedAt, Instant now) {
		this.tripId = tripId;
		this.userId = userId;
		this.status = status;
		this.organiser = organiser;
		this.note = note;
		this.adultConfirmedAt = adultConfirmedAt;
		this.statusAt = now;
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

	public TripMemberStatus getStatus() {
		return status;
	}

	public boolean isOrganiser() {
		return organiser;
	}

	public String getNote() {
		return note;
	}

	public Instant getAdultConfirmedAt() {
		return adultConfirmedAt;
	}

	public int getUnread() {
		return unread;
	}

	public boolean isChangeToAccept() {
		return changeToAccept;
	}

	public Instant getStatusAt() {
		return statusAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
