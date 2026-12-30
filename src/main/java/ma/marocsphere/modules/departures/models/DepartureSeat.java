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

	public void setStatus(SeatStatus status) {
		this.status = status;
	}

	public Instant getStatusAt() {
		return statusAt;
	}
}
