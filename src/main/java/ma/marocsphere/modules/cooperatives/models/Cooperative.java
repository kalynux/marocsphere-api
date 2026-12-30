package ma.marocsphere.modules.cooperatives.models;

import java.time.Instant;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.images.Photo;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * An artisans' cooperative (ADR-001 § 5, D-37). Admins manage the list (3.2), and an artisan
 * who does not find theirs at sign-up types its name: {@code nameKey} (unique, see
 * {@link ma.marocsphere.core.text.NameKey}) keeps "Coopérative Safi" and "cooperative  safi" one
 * cooperative.
 */
@Document(Collections.COOPERATIVES)
public class Cooperative {

	@Id
	private String id;

	private String name;

	private String nameKey;

	private String city;

	/** The artisan whose sign-up created it; null when an admin did. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String createdByUserId;

	/** What its page says (D-211); null until staff write it. */
	private CooperativePage page;

	/** Null: none yet. */
	private Photo cover;

	/** Null when it has none: read {@link #getLicences()}. */
	private List<CooperativePage.Licence> licences;

	/** Null: it has no page on the site. */
	private Instant publishedAt;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	public Cooperative() {
	}

	public Cooperative(String name, String nameKey, String city, String createdByUserId) {
		this.name = name;
		this.nameKey = nameKey;
		this.city = city;
		this.createdByUserId = createdByUserId;
	}

	public String getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public String getNameKey() {
		return nameKey;
	}

	public String getCity() {
		return city;
	}

	/** Sets the name and its {@code nameKey} together, so they never disagree. */
	public void rename(String name, String nameKey) {
		this.name = name;
		this.nameKey = nameKey;
	}

	public void setCity(String city) {
		this.city = city;
	}

	public String getCreatedByUserId() {
		return createdByUserId;
	}

	public CooperativePage getPage() {
		return page;
	}

	public Photo getCover() {
		return cover;
	}

	public List<CooperativePage.Licence> getLicences() {
		return licences == null ? List.of() : licences;
	}

	public Instant getPublishedAt() {
		return publishedAt;
	}

	public boolean isPublished() {
		return publishedAt != null;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
