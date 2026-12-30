package ma.marocsphere.modules.network.models;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/** Who sells a departure, who receives the group, and how the price is shared (D-216). Its id is the departure's. */
@Document(Collections.DEPARTURE_DEALS)
public class DepartureDeal {

	@Id
	private String id;

	@Version
	private Long version;

	@Field(targetType = FieldType.OBJECT_ID)
	private String agencyId;

	/** The agency agreed to sell it, at {@code acceptedPrice}: another price, and it has to agree again. */
	private Instant acceptedAt;

	private Long acceptedPrice;

	@Field(targetType = FieldType.OBJECT_ID)
	private String animatorId;

	private List<PriceShare> shares = new ArrayList<>();

	public DepartureDeal() {
	}

	public DepartureDeal(String departureId) {
		this.id = departureId;
	}

	public boolean isAccepted(long price) {
		return acceptedAt != null && acceptedPrice != null && acceptedPrice == price;
	}

	public void accept(Instant at, long price) {
		this.acceptedAt = at;
		this.acceptedPrice = price;
	}

	public void withdrawAgreement() {
		this.acceptedAt = null;
		this.acceptedPrice = null;
	}

	public String getId() {
		return id;
	}

	public String getAgencyId() {
		return agencyId;
	}

	public void setAgencyId(String agencyId) {
		this.agencyId = agencyId;
	}

	public Instant getAcceptedAt() {
		return acceptedAt;
	}

	public String getAnimatorId() {
		return animatorId;
	}

	public void setAnimatorId(String animatorId) {
		this.animatorId = animatorId;
	}

	public List<PriceShare> getShares() {
		return shares;
	}

	public void setShares(List<PriceShare> shares) {
		this.shares = shares;
	}
}
