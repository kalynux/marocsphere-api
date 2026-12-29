package ma.marocsphere.modules.itineraries.models;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * A client's trip plan (ADR-001 § 12, D-16, D-60): days in order, each a list of stops. The day's
 * number is its place in the list; its date follows from {@code startDate} when there is one.
 * A linked stop keeps a copy of its target's title, so it still reads once the target is gone.
 */
@Document(Collections.ITINERARIES)
public class Itinerary {

	@Id
	private String id;

	@Version
	private Long version;

	@Field(targetType = FieldType.OBJECT_ID)
	private String clientId;

	private String title;

	private LocalDate startDate;

	private String notes;

	/** Made by the assistant (3.9); the client's own are {@code false}. Kept through edits. */
	private boolean generatedByAi;

	private List<Day> days = new ArrayList<>();

	/** The secret of the public link, absent while the trip is private (D-104). */
	private String shareToken;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	/** {@code city} where the day is spent, {@code note} free text. */
	public record Day(String city, String note, List<Stop> stops) {
	}

	/**
	 * {@code refId} the target (null for {@code NOTE}); {@code title} its name when added;
	 * {@code time} {@code "HH:mm"} or null.
	 */
	public record Stop(StopKind kind, @Field(targetType = FieldType.OBJECT_ID) String refId, String title, String time,
			String note) {
	}

	public Itinerary() {
	}

	public Itinerary(String clientId, boolean generatedByAi) {
		this.clientId = clientId;
		this.generatedByAi = generatedByAi;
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

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public LocalDate getStartDate() {
		return startDate;
	}

	public void setStartDate(LocalDate startDate) {
		this.startDate = startDate;
	}

	public String getNotes() {
		return notes;
	}

	public void setNotes(String notes) {
		this.notes = notes;
	}

	public boolean isGeneratedByAi() {
		return generatedByAi;
	}

	public List<Day> getDays() {
		return days;
	}

	public void setDays(List<Day> days) {
		this.days = days == null ? new ArrayList<>() : new ArrayList<>(days);
	}

	public String getShareToken() {
		return shareToken;
	}

	public void setShareToken(String shareToken) {
		this.shareToken = shareToken;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
