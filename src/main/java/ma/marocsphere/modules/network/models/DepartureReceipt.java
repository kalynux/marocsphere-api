package ma.marocsphere.modules.network.models;

import java.time.Instant;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * What an agency wrote that a traveller paid it (D-216), as it was that day. It is never deleted: a wrong one is
 * cancelled with a reason, and stays in the agency's list. It does not replace the agency's own invoice.
 */
@Document(Collections.DEPARTURE_RECEIPTS)
public class DepartureReceipt {

	/** {@code name}: of the proposer; null for the others. */
	public record Line(PriceShare.Role role, String name, long amount, PriceShare.Per per) {
	}

	@Id
	private String id;

	private String number;

	@Field(targetType = FieldType.OBJECT_ID)
	private String departureId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String seatId;

	/** The seat again while the receipt counts, null once cancelled: at most one that counts per traveller. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String liveSeatId;

	/** Null once the traveller's account is closed. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String userId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String agencyId;

	private String agencyName;

	private String licenceNumber;

	private String title;

	private int people;

	private long pricePerPerson;

	private long total;

	private String currency;

	private List<Line> lines;

	private Instant issuedAt;

	private Instant cancelledAt;

	private String cancelReason;

	public DepartureReceipt() {
	}

	public DepartureReceipt(String number, String departureId, String seatId, String userId, Partner agency, String title,
			int people, long pricePerPerson, String currency, List<Line> lines, Instant issuedAt) {
		this.number = number;
		this.departureId = departureId;
		this.seatId = seatId;
		this.liveSeatId = seatId;
		this.userId = userId;
		this.agencyId = agency.getId();
		this.agencyName = agency.getName();
		this.licenceNumber = agency.getLicenceNumber();
		this.title = title;
		this.people = people;
		this.pricePerPerson = pricePerPerson;
		this.total = pricePerPerson * people;
		this.currency = currency;
		this.lines = lines;
		this.issuedAt = issuedAt;
	}

	public String getId() {
		return id;
	}

	public String getNumber() {
		return number;
	}

	public String getDepartureId() {
		return departureId;
	}

	public String getSeatId() {
		return seatId;
	}

	public String getAgencyId() {
		return agencyId;
	}

	public String getAgencyName() {
		return agencyName;
	}

	public String getLicenceNumber() {
		return licenceNumber;
	}

	public String getTitle() {
		return title;
	}

	public int getPeople() {
		return people;
	}

	public long getPricePerPerson() {
		return pricePerPerson;
	}

	public long getTotal() {
		return total;
	}

	public String getCurrency() {
		return currency;
	}

	public List<Line> getLines() {
		return lines;
	}

	public Instant getIssuedAt() {
		return issuedAt;
	}

	public Instant getCancelledAt() {
		return cancelledAt;
	}

	public String getCancelReason() {
		return cancelReason;
	}
}
