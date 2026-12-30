package ma.marocsphere.modules.trips.models;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.text.NameKey;
import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * Travellers who make a trip together (D-212): one of them opens it with a city, dates and a number of places, and
 * accepts who joins. {@code memberCount} only moves by atomic updates ({@code TripService}).
 */
@Document(Collections.TRIP_GROUPS)
public class TripGroup {

	@Id
	private String id;

	@Version
	private Long version;

	@Field(targetType = FieldType.OBJECT_ID)
	private String organiserUserId;

	/** A copy: the trips of a suspended account are not shown to others. */
	private boolean organiserEnabled = true;

	private TripStatus status = TripStatus.OPEN;

	private String title;

	private String description;

	private String city;

	/** What the city is searched by: no case, no accents. */
	private String cityKey;

	private LocalDate startDate;

	private LocalDate endDate;

	/** The organiser included. */
	private int places;

	/** The organiser included. */
	private int memberCount = 1;

	/** Codes of two letters. */
	private List<String> languages = new ArrayList<>();

	/** The interest this trip is about, or null. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String interestGroupId;

	private Instant hiddenAt;

	private String hiddenReason;

	@Field(targetType = FieldType.OBJECT_ID)
	private String hiddenBy;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	public TripGroup() {
	}

	public TripGroup(String organiserUserId) {
		this.organiserUserId = organiserUserId;
	}

	public String getId() {
		return id;
	}

	public Long getVersion() {
		return version;
	}

	public String getOrganiserUserId() {
		return organiserUserId;
	}

	public boolean isOrganiserEnabled() {
		return organiserEnabled;
	}

	public TripStatus getStatus() {
		return status;
	}

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public String getCity() {
		return city;
	}

	public void setCity(String city) {
		this.city = city;
		this.cityKey = NameKey.of(city);
	}

	public String getCityKey() {
		return cityKey;
	}

	public LocalDate getStartDate() {
		return startDate;
	}

	public void setStartDate(LocalDate startDate) {
		this.startDate = startDate;
	}

	public LocalDate getEndDate() {
		return endDate;
	}

	public void setEndDate(LocalDate endDate) {
		this.endDate = endDate;
	}

	public int getPlaces() {
		return places;
	}

	public void setPlaces(int places) {
		this.places = places;
	}

	public int getMemberCount() {
		return memberCount;
	}

	public List<String> getLanguages() {
		return languages;
	}

	public void setLanguages(List<String> languages) {
		this.languages = languages;
	}

	public String getInterestGroupId() {
		return interestGroupId;
	}

	public void setInterestGroupId(String interestGroupId) {
		this.interestGroupId = interestGroupId;
	}

	public boolean isHidden() {
		return hiddenAt != null;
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

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
