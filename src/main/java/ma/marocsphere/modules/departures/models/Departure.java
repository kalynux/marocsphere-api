package ma.marocsphere.modules.departures.models;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.text.NameKey;
import ma.marocsphere.modules.bookings.models.ProviderHold;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.bookings.services.SlotCalculator;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * A trip on a fixed date that a certified guide or a cooperative offers to travellers who do not know each other
 * (D-213). It leaves once {@code minPeople} are in, or is cancelled after {@code decideBy}. MarocSphere takes no money:
 * the price is what each person pays the host on the spot. {@code peopleCount} and {@code status} only move by atomic
 * updates ({@code DepartureService}).
 */
@Document(Collections.DEPARTURES)
public class Departure {

	@Id
	private String id;

	@Version
	private Long version;

	private HostType hostType;

	/** A guide's departure, else null. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String guideId;

	/** The guide's account; null for a cooperative, which has none: staff keep its departures. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String hostUserId;

	/** A cooperative's departure, else null. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String cooperativeId;

	/** The member of the cooperative who receives the travellers, else null. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String artisanId;

	private DepartureStatus status = DepartureStatus.OPEN;

	/** Null while staff have not read a guide's first one. */
	private Instant approvedAt;

	private String title;

	private String description;

	private String city;

	/** What the city is searched by: no case, no accents. */
	private String cityKey;

	private String meetingPoint;

	private LocalDate startDate;

	/** {@code 09:00}, in Morocco. */
	private String startTime;

	private LocalDate endDate;

	/** The last day to join while too few people are in: the day after, it is cancelled. */
	private LocalDate decideBy;

	private int minPeople;

	private int maxPeople;

	private int peopleCount;

	/** In MAD minor units. */
	private long pricePerPerson;

	private String currency = "MAD";

	/** What the price pays, in the host's words. */
	private List<String> included = new ArrayList<>();

	private List<ProgrammeStep> programme = new ArrayList<>();

	private List<String> languages = new ArrayList<>();

	/** Staff look at something: nobody finds or joins it meanwhile (D-216). */
	private Instant pausedAt;

	private Instant confirmedAt;

	private Instant cancelledAt;

	private CancelCause cancelCause;

	private String cancelReason;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	public Departure() {
	}

	/** {@code approvedAt} null: staff read it first. */
	public static Departure ofGuide(String guideId, String userId, Instant approvedAt) {
		Departure d = new Departure();
		d.hostType = HostType.GUIDE;
		d.guideId = guideId;
		d.hostUserId = userId;
		d.approvedAt = approvedAt;
		d.status = approvedAt == null ? DepartureStatus.PROPOSED : DepartureStatus.OPEN;
		return d;
	}

	public static Departure ofCooperative(String cooperativeId, Instant approvedAt) {
		Departure d = new Departure();
		d.hostType = HostType.COOPERATIVE;
		d.cooperativeId = cooperativeId;
		d.approvedAt = approvedAt;
		return d;
	}

	public int days() {
		return (int) ChronoUnit.DAYS.between(startDate, endDate) + 1;
	}

	public Instant startAt() {
		return startDate.atTime(LocalTime.parse(startTime)).atZone(SlotCalculator.ZONE).toInstant();
	}

	/** From the meeting to the end of the last day: its guide or artisan has no other session then. */
	public ProviderHold hold() {
		return new ProviderHold(id, hostType == HostType.GUIDE ? ProviderType.GUIDE : ProviderType.ARTISAN,
				hostType == HostType.GUIDE ? guideId : artisanId, startAt(),
				endDate.plusDays(1).atStartOfDay(SlotCalculator.ZONE).toInstant());
	}

	public void setCity(String city) {
		this.city = city;
		this.cityKey = NameKey.of(city);
	}

	public String getId() {
		return id;
	}

	public Long getVersion() {
		return version;
	}

	public HostType getHostType() {
		return hostType;
	}

	public String getGuideId() {
		return guideId;
	}

	public String getHostUserId() {
		return hostUserId;
	}

	public String getCooperativeId() {
		return cooperativeId;
	}

	public String getArtisanId() {
		return artisanId;
	}

	public void setArtisanId(String artisanId) {
		this.artisanId = artisanId;
	}

	public Instant getApprovedAt() {
		return approvedAt;
	}

	public DepartureStatus getStatus() {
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

	public String getCityKey() {
		return cityKey;
	}

	public String getMeetingPoint() {
		return meetingPoint;
	}

	public void setMeetingPoint(String meetingPoint) {
		this.meetingPoint = meetingPoint;
	}

	public LocalDate getStartDate() {
		return startDate;
	}

	public void setStartDate(LocalDate startDate) {
		this.startDate = startDate;
	}

	public String getStartTime() {
		return startTime;
	}

	public void setStartTime(String startTime) {
		this.startTime = startTime;
	}

	public LocalDate getEndDate() {
		return endDate;
	}

	public void setEndDate(LocalDate endDate) {
		this.endDate = endDate;
	}

	public LocalDate getDecideBy() {
		return decideBy;
	}

	public void setDecideBy(LocalDate decideBy) {
		this.decideBy = decideBy;
	}

	public int getMinPeople() {
		return minPeople;
	}

	public void setMinPeople(int minPeople) {
		this.minPeople = minPeople;
	}

	public int getMaxPeople() {
		return maxPeople;
	}

	public void setMaxPeople(int maxPeople) {
		this.maxPeople = maxPeople;
	}

	public int getPeopleCount() {
		return peopleCount;
	}

	public long getPricePerPerson() {
		return pricePerPerson;
	}

	public void setPricePerPerson(long pricePerPerson) {
		this.pricePerPerson = pricePerPerson;
	}

	public String getCurrency() {
		return currency;
	}

	public List<String> getIncluded() {
		return included;
	}

	public void setIncluded(List<String> included) {
		this.included = included;
	}

	public List<ProgrammeStep> getProgramme() {
		return programme;
	}

	public void setProgramme(List<ProgrammeStep> programme) {
		this.programme = programme;
	}

	public List<String> getLanguages() {
		return languages;
	}

	public void setLanguages(List<String> languages) {
		this.languages = languages;
	}

	public Instant getPausedAt() {
		return pausedAt;
	}

	public Instant getConfirmedAt() {
		return confirmedAt;
	}

	public Instant getCancelledAt() {
		return cancelledAt;
	}

	public CancelCause getCancelCause() {
		return cancelCause;
	}

	public String getCancelReason() {
		return cancelReason;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
