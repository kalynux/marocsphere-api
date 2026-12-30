package ma.marocsphere.modules.network.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/** A partner tells staff that something is wrong with a departure (D-216). It decides nothing by itself: staff look. */
@Document(Collections.PARTNER_REPORTS)
public class PartnerReport {

	@Id
	private String id;

	@Field(targetType = FieldType.OBJECT_ID)
	private String partnerId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String departureId;

	private String text;

	private Instant createdAt;

	private Instant closedAt;

	private String answer;

	public PartnerReport() {
	}

	public PartnerReport(String partnerId, String departureId, String text, Instant at) {
		this.partnerId = partnerId;
		this.departureId = departureId;
		this.text = text;
		this.createdAt = at;
	}

	public String getId() {
		return id;
	}

	public String getPartnerId() {
		return partnerId;
	}

	public String getDepartureId() {
		return departureId;
	}

	public String getText() {
		return text;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getClosedAt() {
		return closedAt;
	}

	public String getAnswer() {
		return answer;
	}
}
