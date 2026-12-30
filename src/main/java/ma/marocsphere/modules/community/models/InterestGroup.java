package ma.marocsphere.modules.community.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.images.Photo;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * People who share an interest (P6.1, D-103): created by staff, joined by travellers. The slug is its address on the
 * site and never changes. Archived, nobody sees it any more; its posts stay, without their group.
 */
@Document(Collections.INTEREST_GROUPS)
public class InterestGroup {

	/** The same words in the three languages of the site. */
	public record Texts(String fr, String en, String ar) {
	}

	@Id
	private String id;

	private String slug;

	private Texts name;

	private Texts description;

	/** Null: none yet. */
	private Photo cover;

	/** Its place in the list, smallest first. */
	private int position;

	private Instant archivedAt;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	public InterestGroup() {
	}

	public InterestGroup(String slug, Texts name, Texts description, int position) {
		this.slug = slug;
		this.name = name;
		this.description = description;
		this.position = position;
	}

	public boolean isArchived() {
		return archivedAt != null;
	}

	public String getId() {
		return id;
	}

	public String getSlug() {
		return slug;
	}

	public Texts getName() {
		return name;
	}

	public Texts getDescription() {
		return description;
	}

	public Photo getCover() {
		return cover;
	}

	public int getPosition() {
		return position;
	}

	public Instant getArchivedAt() {
		return archivedAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
