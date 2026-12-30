package ma.marocsphere.modules.network.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** Someone asks to work with MarocSphere (D-217). Erased once staff answered: what is kept is the partner. */
@Document(Collections.PARTNER_APPLICATIONS)
public class PartnerApplication {

	@Id
	private String id;

	private PartnerKind kind;

	private String name;

	private String city;

	private String contact;

	private String licenceNumber;

	private String message;

	private Instant createdAt;

	public PartnerApplication() {
	}

	public PartnerApplication(PartnerKind kind, String name, String city, String contact, String licenceNumber, String message,
			Instant at) {
		this.kind = kind;
		this.name = name;
		this.city = city;
		this.contact = contact;
		this.licenceNumber = licenceNumber;
		this.message = message;
		this.createdAt = at;
	}

	public String getId() {
		return id;
	}

	public PartnerKind getKind() {
		return kind;
	}

	public String getName() {
		return name;
	}

	public String getCity() {
		return city;
	}

	public String getContact() {
		return contact;
	}

	public String getLicenceNumber() {
		return licenceNumber;
	}

	public String getMessage() {
		return message;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
