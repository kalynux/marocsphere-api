package ma.marocsphere.modules.community.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/** One person likes one post, once (unique index); {@code posts.likeCount} moves with it, in one transaction. */
@Document(Collections.POST_LIKES)
public class PostLike {

	@Id
	private String id;

	@Field(targetType = FieldType.OBJECT_ID)
	private String postId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String userId;

	@CreatedDate
	private Instant createdAt;

	public PostLike() {
	}

	public PostLike(String postId, String userId) {
		this.postId = postId;
		this.userId = userId;
	}

	public String getId() {
		return id;
	}

	public String getPostId() {
		return postId;
	}

	public String getUserId() {
		return userId;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
