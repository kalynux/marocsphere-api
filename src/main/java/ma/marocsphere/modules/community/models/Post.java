package ma.marocsphere.modules.community.models;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.images.GalleryImage;
import ma.marocsphere.core.images.HasGallery;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * What a traveller shares (P6.1, D-103). Written as a draft while its photos go up, then published for good: a
 * published post is never edited, so what people liked and reported is what is shown. From then on it only changes
 * by atomic updates ({@code PostService}), never by a save, which would lose likes.
 */
@Document(Collections.POSTS)
public class Post implements HasGallery {

	/** The item is read when the post is shown: one that left the site is left out. */
	public record Tag(PostTagType type, @Field(targetType = FieldType.OBJECT_ID) String itemId) {
	}

	@Id
	private String id;

	@Version
	private Long version;

	@Field(targetType = FieldType.OBJECT_ID)
	private String authorUserId;

	/** A copy: the posts of a suspended account are not shown. */
	private boolean authorEnabled = true;

	/** {@code DRAFT} or {@code PUBLISHED}. */
	private PublicationStatus status = PublicationStatus.DRAFT;

	private String text;

	private List<GalleryImage> images = new ArrayList<>();

	@Field(targetType = FieldType.OBJECT_ID)
	private String groupId;

	private List<Tag> tags = new ArrayList<>();

	private int likeCount;

	private Instant publishedAt;

	private Instant hiddenAt;

	private String hiddenReason;

	/** Who hid it; null when the reports did. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String hiddenBy;

	/** Hidden by the number of reports, until staff look at it. */
	private boolean hiddenAutomatically;

	/** When staff looked at it and left it on the site: from then on only they hide it. */
	private Instant checkedAt;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	public Post() {
	}

	public Post(String authorUserId) {
		this.authorUserId = authorUserId;
	}

	/** Everybody sees it. {@code PostService.publicCriteria()} is the same rule for a query: change both. */
	public boolean isPublic() {
		return isPublished() && authorEnabled && hiddenAt == null;
	}

	public boolean isPublished() {
		return status == PublicationStatus.PUBLISHED;
	}

	public boolean isHidden() {
		return hiddenAt != null;
	}

	@Override
	public String getId() {
		return id;
	}

	public Long getVersion() {
		return version;
	}

	public String getAuthorUserId() {
		return authorUserId;
	}

	public PublicationStatus getStatus() {
		return status;
	}

	public String getText() {
		return text;
	}

	public void setText(String text) {
		this.text = text;
	}

	@Override
	public List<GalleryImage> getImages() {
		return images;
	}

	@Override
	public void setImages(List<GalleryImage> images) {
		this.images = images;
	}

	public String getGroupId() {
		return groupId;
	}

	public void setGroupId(String groupId) {
		this.groupId = groupId;
	}

	public List<Tag> getTags() {
		return tags;
	}

	public void setTags(List<Tag> tags) {
		this.tags = tags;
	}

	public int getLikeCount() {
		return likeCount;
	}

	public Instant getPublishedAt() {
		return publishedAt;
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

	public boolean isHiddenAutomatically() {
		return hiddenAutomatically;
	}

	public Instant getCheckedAt() {
		return checkedAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
