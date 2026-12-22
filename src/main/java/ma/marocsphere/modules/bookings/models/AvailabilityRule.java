package ma.marocsphere.modules.bookings.models;

import java.time.Instant;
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
 * When an offering can be booked (ADR-002 D-2): windows repeated every week, minus whole blocked
 * days, in {@code timezone} (always {@code Africa/Casablanca} for now). One per offering. Slots
 * are computed from it, never stored. No rule, or no window, means nothing can be booked.
 *
 * <p>{@code blockedDates} are local dates, {@code yyyy-MM-dd} strings: stored as dates, MongoDB
 * would keep a UTC midnight that is the day before in Morocco half the year.
 */
@Document(Collections.AVAILABILITY_RULES)
public class AvailabilityRule {

	@Id
	private String id;

	@Version
	private Long version;

	private OfferingType offeringType;

	@Field(targetType = FieldType.OBJECT_ID)
	private String offeringId;

	private ProviderType providerType;

	@Field(targetType = FieldType.OBJECT_ID)
	private String providerId;

	private String timezone;

	private List<WeeklyWindow> weekly = new ArrayList<>();

	private List<String> blockedDates = new ArrayList<>();

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	protected AvailabilityRule() {
	}

	public AvailabilityRule(OfferingType offeringType, String offeringId, ProviderType providerType, String providerId,
			String timezone) {
		this.offeringType = offeringType;
		this.offeringId = offeringId;
		this.providerType = providerType;
		this.providerId = providerId;
		this.timezone = timezone;
	}

	public String getId() {
		return id;
	}

	public Long getVersion() {
		return version;
	}

	public OfferingType getOfferingType() {
		return offeringType;
	}

	public String getOfferingId() {
		return offeringId;
	}

	public ProviderType getProviderType() {
		return providerType;
	}

	public String getProviderId() {
		return providerId;
	}

	public String getTimezone() {
		return timezone;
	}

	public List<WeeklyWindow> getWeekly() {
		return weekly;
	}

	public void setWeekly(List<WeeklyWindow> weekly) {
		this.weekly = weekly;
	}

	public List<String> getBlockedDates() {
		return blockedDates;
	}

	public void setBlockedDates(List<String> blockedDates) {
		this.blockedDates = blockedDates;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
