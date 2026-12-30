package ma.marocsphere.modules.departures.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/** A traveller in a departure, with the people who come with them (D-213). One per person and departure. */
@Document(Collections.DEPARTURE_SEATS)
public class DepartureSeat {

	@Id
	private String id;

	@Field(targetType = FieldType.OBJECT_ID)
	private String departureId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String userId;

	private SeatStatus status = SeatStatus.JOINED;

	/** The traveller included. */
	private int people;

	/** For the host. */
	private String note;

	private Instant adultConfirmedAt;

	private Instant statusAt;

	/** They said, in the last days, that they still come (D-214); null while they did not. */
	private Instant comingAt;

	/** Whose code they came with (D-216), else null: one only. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String proposerId;

	/** That partner may read their first name. */
	private boolean nameShared;

	/** How many of them came; null while nobody said. */
	private Integer presentPeople;

	private SeatReview review;

	public DepartureSeat() {
	}

	public DepartureSeat(String departureId, String userId, int people, String note, Instant at) {
		this.departureId = departureId;
		this.userId = userId;
		this.people = people;
		this.note = note;
		this.adultConfirmedAt = at;
		this.statusAt = at;
	}

	public String getId() {
		return id;
	}

	public String getDepartureId() {
		return departureId;
	}

	public String getUserId() {
		return userId;
	}

	public SeatStatus getStatus() {
		return status;
	}

	public int getPeople() {
		return people;
	}

	public String getNote() {
		return note;
	}

	public Instant getAdultConfirmedAt() {
		return adultConfirmedAt;
	}

	public Instant getComingAt() {
		return comingAt;
	}

	public void setComingAt(Instant comingAt) {
		this.comingAt = comingAt;
	}

	public String getProposerId() {
		return proposerId;
	}

	public boolean isNameShared() {
		return nameShared;
	}

	public void setProposer(String proposerId, boolean nameShared) {
		this.proposerId = proposerId;
		this.nameShared = proposerId != null && nameShared;
	}

	public Integer getPresentPeople() {
		return presentPeople;
	}

	public SeatReview getReview() {
		return review;
	}

	public void setStatus(SeatStatus status) {
		this.status = status;
	}

	public Instant getStatusAt() {
		return statusAt;
	}
}
