package ma.marocsphere.modules.dmcs.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * A DMC (destination management company) profile, ADR-001 § 6. Kept minimal (D-18): admins
 * manage them, and artisans and guides may point at one ({@code dmcId}). No dashboard yet, so the
 * account cannot sign in (D-36).
 */
@Document(Collections.DMCS)
public class Dmc {

	@Id
	private String id;

	@Field(targetType = FieldType.OBJECT_ID)
	private String userId;

	private String companyName;

	private String coverageArea;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	public Dmc() {
	}

	public Dmc(String userId, String companyName, String coverageArea) {
		this.userId = userId;
		this.companyName = companyName;
		this.coverageArea = coverageArea;
	}

	public String getId() {
		return id;
	}

	public String getUserId() {
		return userId;
	}

	public String getCompanyName() {
		return companyName;
	}

	public void setCompanyName(String companyName) {
		this.companyName = companyName;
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
