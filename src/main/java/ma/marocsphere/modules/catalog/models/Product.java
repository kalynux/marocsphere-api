package ma.marocsphere.modules.catalog.models;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.images.GalleryImage;
import ma.marocsphere.core.images.HasGallery;
import ma.marocsphere.modules.catalog.sustainability.Sustainability;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * An artisan's product (ADR-001 § 8, ADR-002 D-1): something to order ({@code sale}), a
 * workshop to book ({@code workshop}), or both. Soft-deleted ({@code deletedAt}, D-4).
 *
 * <p>{@code artisanEnabled} copies "the artisan's account is ENABLED", kept in step when an
 * admin suspends, reactivates or closes it, so the marketplace filters on this collection alone.
 * {@code hiddenAt}: staff took it off the marketplace (D-80), whatever its status.
 * {@code version} makes two concurrent edits fail instead of one silently undoing the other.
 */
@Document(Collections.PRODUCTS)
public class Product implements HasGallery {

	@Id
	private String id;

	@Version
	private Long version;

	@Field(targetType = FieldType.OBJECT_ID)
	private String artisanId;

	private boolean artisanEnabled = true;

	private String name;

	private String description;

	private ProductCategory category;

	private List<String> materials = new ArrayList<>();

	private String manufacturingProcess;

	private PublicationStatus status = PublicationStatus.DRAFT;

	private Instant publishedAt;

	private SaleOption sale;

	private WorkshopOption workshop;

	private List<GalleryImage> images = new ArrayList<>();

	private Sustainability sustainability;

	private double ratingAverage;

	private int ratingCount;

	private Instant deletedAt;

	/** Since when MarocSphere hides it (D-80); null when it does not. */
	private Instant hiddenAt;

	private String hiddenReason;

	/** The staff member who hid it, or changed the reason last. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String hiddenBy;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	protected Product() {
	}

	public Product(String artisanId) {
		this.artisanId = artisanId;
	}

	public boolean isSaleEnabled() {
		return sale != null && sale.enabled();
	}

	public boolean isWorkshopEnabled() {
		return workshop != null && workshop.enabled();
	}

	public boolean isPublished() {
		return status == PublicationStatus.PUBLISHED;
	}

	/** On the marketplace: published, not deleted, not hidden by staff, the artisan's account enabled. */
	public boolean isPublic() {
		return isPublished() && deletedAt == null && hiddenAt == null && artisanEnabled;
	}

	public boolean isHidden() {
		return hiddenAt != null;
	}

	/** Hides it, or replaces the reason; {@code hiddenAt} stays the moment it left the marketplace. */
	public void hide(Instant at, String reason, String staffUserId) {
		if (hiddenAt == null) {
			hiddenAt = at;
		}
		hiddenReason = reason;
		hiddenBy = staffUserId;
	}

	public void unhide() {
		hiddenAt = null;
		hiddenReason = null;
		hiddenBy = null;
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

	@Override
	public String getId() {
		return id;
	}

	public Long getVersion() {
		return version;
	}

	public String getArtisanId() {
		return artisanId;
	}

	public boolean isArtisanEnabled() {
		return artisanEnabled;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public ProductCategory getCategory() {
		return category;
	}

	public void setCategory(ProductCategory category) {
		this.category = category;
	}

	public List<String> getMaterials() {
		return materials;
	}

	public void setMaterials(List<String> materials) {
		this.materials = materials == null ? new ArrayList<>() : new ArrayList<>(materials);
	}

	public String getManufacturingProcess() {
		return manufacturingProcess;
	}

	public void setManufacturingProcess(String manufacturingProcess) {
		this.manufacturingProcess = manufacturingProcess;
	}

	public PublicationStatus getStatus() {
		return status;
	}

	public void setStatus(PublicationStatus status) {
		this.status = status;
	}

	public Instant getPublishedAt() {
		return publishedAt;
	}

	public void setPublishedAt(Instant publishedAt) {
		this.publishedAt = publishedAt;
	}

	public SaleOption getSale() {
		return sale;
	}

	public void setSale(SaleOption sale) {
		this.sale = sale;
	}

	public WorkshopOption getWorkshop() {
		return workshop;
	}

	public void setWorkshop(WorkshopOption workshop) {
		this.workshop = workshop;
	}

	@Override
	public List<GalleryImage> getImages() {
		return images;
	}

	@Override
	public void setImages(List<GalleryImage> images) {
		this.images = images == null ? new ArrayList<>() : new ArrayList<>(images);
	}

	public Sustainability getSustainability() {
		return sustainability;
	}

	public void setSustainability(Sustainability sustainability) {
		this.sustainability = sustainability;
	}

	public double getRatingAverage() {
		return ratingAverage;
	}

	public int getRatingCount() {
		return ratingCount;
	}

	public Instant getDeletedAt() {
		return deletedAt;
	}

	public void setDeletedAt(Instant deletedAt) {
		this.deletedAt = deletedAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
