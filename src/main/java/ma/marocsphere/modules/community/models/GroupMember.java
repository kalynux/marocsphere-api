package ma.marocsphere.modules.community.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/** One person is in one interest group, once (unique index). */
@Document(Collections.GROUP_MEMBERS)
public class GroupMember {

	@Id
	private String id;

	@Field(targetType = FieldType.OBJECT_ID)
	private String groupId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String userId;

	@CreatedDate
	private Instant createdAt;

	public GroupMember() {
	}

	public GroupMember(String groupId, String userId) {
		this.groupId = groupId;
		this.userId = userId;
	}

	public String getId() {
		return id;
	}

	public String getGroupId() {
		return groupId;
	}

	public String getUserId() {
		return userId;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
