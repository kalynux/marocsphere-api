package ma.marocsphere.modules.passports.models;

import java.time.Instant;
import java.time.LocalDate;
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
 * What is known of one object, behind the QR code stuck on it (D-215): facts with their dates, never a label or a medal.
 * The object may be sold, and its product gone, so the facts are written here and not read from the product. Its
 * {@code number} is printed: it never changes, is never given again, and a passport is never deleted, only taken off the
 * site. The artisan's name is published only once they agreed ({@code nameAgreedOn}).
 */
@Document(Collections.PASSPORTS)
public class Passport {

	@Id
	private String id;

	@Version
	private Long version;

	private int number;

	@Field(targetType = FieldType.OBJECT_ID)
	private String productId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String artisanId;

	private String name;

	private boolean uniquePiece;

	private List<PassportFact> facts = List.of();

	/** The artisan's own words. */
	private String words;

	private LocalDate nameAgreedOn;

	private Instant publishedAt;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	protected Passport() {
	}

	public Passport(int number, String productId, String artisanId) {
		this.number = number;
		this.productId = productId;
		this.artisanId = artisanId;
	}

	public void write(String name, boolean uniquePiece, List<PassportFact> facts, String words, LocalDate nameAgreedOn) {
		this.name = name;
		this.uniquePiece = uniquePiece;
		this.facts = List.copyOf(facts);
		this.words = words;
		this.nameAgreedOn = nameAgreedOn;
	}

	/** Who made it, with their agreement: without both, nothing to publish. */
	public boolean isComplete() {
		return nameAgreedOn != null && facts.stream().anyMatch(f -> f.kind() == PassportFact.Kind.MAKER);
	}

	public String getId() {
		return id;
	}

	public int getNumber() {
		return number;
	}

	public String getProductId() {
		return productId;
	}

	public String getArtisanId() {
		return artisanId;
	}

	public String getName() {
		return name;
	}

	public boolean isUniquePiece() {
		return uniquePiece;
	}

	public List<PassportFact> getFacts() {
		return facts;
	}

	public String getWords() {
		return words;
	}

	public LocalDate getNameAgreedOn() {
		return nameAgreedOn;
	}

	public Instant getPublishedAt() {
		return publishedAt;
	}

	public void setPublishedAt(Instant publishedAt) {
		this.publishedAt = publishedAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
