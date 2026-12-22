package ma.marocsphere.modules.support.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/** A SUPPORT account's profile (ADR-001 § 7): what they handle. Created by admins (3.7). */
@Document(Collections.SUPPORT_AGENTS)
public class SupportAgent {

	@Id
	private String id;

	@Field(targetType = FieldType.OBJECT_ID)
	private String userId;

	private String specialty;

	private String coverageArea;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	public SupportAgent() {
	}

	public SupportAgent(String userId, String specialty, String coverageArea) {
		this.userId = userId;
		this.specialty = specialty;
		this.coverageArea = coverageArea;
	}

	public String getId() {
		return id;
	}

	public String getUserId() {
		return userId;
	}

	public String getSpecialty() {
		return specialty;
	}

	public void setSpecialty(String specialty) {
		this.specialty = specialty;
	}

	public String getCoverageArea() {
		return coverageArea;
	}

	public void setCoverageArea(String coverageArea) {
		this.coverageArea = coverageArea;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
