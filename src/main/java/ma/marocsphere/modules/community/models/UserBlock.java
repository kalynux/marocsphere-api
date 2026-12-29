package ma.marocsphere.modules.community.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/** Someone no longer wants to see what another person posts, once per pair (unique index). The other is not told. */
@Document(Collections.USER_BLOCKS)
public class UserBlock {

	@Id
	private String id;

	@Field(targetType = FieldType.OBJECT_ID)
	private String blockerUserId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String blockedUserId;

	@CreatedDate
	private Instant createdAt;

	public UserBlock() {
	}

	public UserBlock(String blockerUserId, String blockedUserId) {
		this.blockerUserId = blockerUserId;
		this.blockedUserId = blockedUserId;
	}

	public String getId() {
		return id;
	}

	public String getBlockerUserId() {
		return blockerUserId;
	}

	public String getBlockedUserId() {
		return blockedUserId;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
