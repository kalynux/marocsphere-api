package ma.marocsphere.modules.landmarks.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.text.NameKey;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * A place to visit on the client map (ADR-001 § 12): a mosque, a palace, a garden. Admins keep the
 * list, by hand or by CSV import (3.8). Unique by name and zone, compared without case or accents
 * ({@code nameKey}, {@code zoneKey}). Entry fee in MAD minor units (ADR-001 D-1).
 */
@Document(Collections.LANDMARKS)
public class Landmark {

	public static final String MAD = "MAD";

	@Id
	private String id;

	@Version
	private Long version;

	private String name;

	/** {@code NameKey.of(name)}. */
	private String nameKey;

	private String description;

	private LandmarkCategory category;

	/** The city or region, as typed ("Marrakech", "Vallée du Drâa"). */
	private String zone;

	/** {@code NameKey.of(zone)}: the zone filter ignores case and accents. */
	private String zoneKey;

	/** GeoJSON: x is the longitude, y the latitude. */
	private GeoJsonPoint location;

	private long entryFee;

	private String currency = MAD;

	/** Worked out from {@code entryFee} on every save. */
	private PriceCategory priceCategory = PriceCategory.FREE;

	private boolean unesco;

	private String historicalPeriod;

	private String architecturalNotes;

	private String intangibleHeritage;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	public String getId() {
		return id;
	}

	public Long getVersion() {
		return version;
	}

	public String getName() {
		return name;
	}

	/** Also sets {@code nameKey}. */
	public void setName(String name) {
		this.name = name;
		this.nameKey = NameKey.of(name);
	}

	public String getNameKey() {
		return nameKey;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public LandmarkCategory getCategory() {
		return category;
	}

	public void setCategory(LandmarkCategory category) {
		this.category = category;
	}

	public String getZone() {
		return zone;
	}

	/** Also sets {@code zoneKey}. */
	public void setZone(String zone) {
		this.zone = zone;
		this.zoneKey = NameKey.of(zone);
	}

	public String getZoneKey() {
		return zoneKey;
	}

	public GeoJsonPoint getLocation() {
		return location;
	}

	public double getLatitude() {
		return location == null ? 0 : location.getY();
	}

	public double getLongitude() {
		return location == null ? 0 : location.getX();
	}

	public void setPosition(double latitude, double longitude) {
		this.location = new GeoJsonPoint(longitude, latitude);
	}

	public long getEntryFee() {
		return entryFee;
	}

	/** Also sets {@code priceCategory}. */
	public void setEntryFee(long entryFee) {
		this.entryFee = entryFee;
		this.priceCategory = PriceCategory.of(entryFee);
	}

	public String getCurrency() {
		return currency;
	}

	public PriceCategory getPriceCategory() {
		return priceCategory;
	}

	public boolean isUnesco() {
		return unesco;
	}

	public void setUnesco(boolean unesco) {
		this.unesco = unesco;
	}

	public String getHistoricalPeriod() {
		return historicalPeriod;
	}

	public void setHistoricalPeriod(String historicalPeriod) {
		this.historicalPeriod = historicalPeriod;
	}

	public String getArchitecturalNotes() {
		return architecturalNotes;
	}

	public void setArchitecturalNotes(String architecturalNotes) {
		this.architecturalNotes = architecturalNotes;
	}

	public String getIntangibleHeritage() {
		return intangibleHeritage;
	}

	public void setIntangibleHeritage(String intangibleHeritage) {
		this.intangibleHeritage = intangibleHeritage;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
