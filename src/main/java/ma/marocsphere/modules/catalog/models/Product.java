package ma.marocsphere.modules.catalog.models;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.core.database.Collections;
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
 * {@code version} makes two concurrent edits fail instead of one silently undoing the other.
 */
@Document(Collections.PRODUCTS)
public class Product {

	public static final int MAX_IMAGES = 10;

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

	private List<ProductImage> images = new ArrayList<>();

	private Sustainability sustainability;

	private double ratingAverage;

	private int ratingCount;

	private Instant deletedAt;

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

	/** On the marketplace: published, not deleted, the artisan's account enabled. */
	public boolean isPublic() {
		return isPublished() && deletedAt == null && artisanEnabled;
	}

	public ProductImage cover() {
		return images.stream().filter(ProductImage::cover).findFirst().orElse(null);
	}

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

	public List<ProductImage> getImages() {
		return images;
	}

	public void setImages(List<ProductImage> images) {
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
