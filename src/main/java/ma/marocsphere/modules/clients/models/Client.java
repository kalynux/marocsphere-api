package ma.marocsphere.modules.clients.models;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.common.Address;
import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/** A CLIENT's profile (ADR-001 § 2): delivery addresses. Endpoints come in 3.2. */
@Document(Collections.CLIENTS)
public class Client {

	@Id
	private String id;

	@Field(targetType = FieldType.OBJECT_ID)
	private String userId;

	private List<Address> addresses = new ArrayList<>();

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	public Client() {
	}

	public Client(String userId) {
		this.userId = userId;
	}

	public String getId() {
		return id;
	}

	public String getUserId() {
		return userId;
	}

	public List<Address> getAddresses() {
		return addresses;
	}

	public void setAddresses(List<Address> addresses) {
		this.addresses = addresses == null ? new ArrayList<>() : addresses;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
