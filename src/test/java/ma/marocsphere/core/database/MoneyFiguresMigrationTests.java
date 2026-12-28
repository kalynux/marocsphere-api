package ma.marocsphere.core.database;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import ma.marocsphere.support.ApiTest;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

/** Migration 0024: the day the payments charged before were charged, the indexes of the money figures. */
class MoneyFiguresMigrationTests extends ApiTest {

	static final String ID = "0024-money-figures";

	static final Date STARTED = Date.from(Instant.parse("2026-11-30T10:00:00Z"));

	static final Date CHARGED = Date.from(Instant.parse("2026-12-02T08:30:00Z"));

	static final Date LATER = Date.from(Instant.parse("2026-12-09T08:30:00Z"));

	ObjectId payment(String purpose, Object purposeId, String status) {
		ObjectId id = new ObjectId();
		mongo.getCollection(Collections.PAYMENTS)
			.insertOne(new Document("_id", id).append("purpose", purpose).append("purposeId", purposeId)
				.append("providerIntentId", id.toHexString()).append("status", status).append("createdAt", STARTED)
				.append("updatedAt", LATER));
		return id;
	}

	Document read(ObjectId id) {
		return mongo.getCollection(Collections.PAYMENTS).find(new Document("_id", id)).first();
	}

	void order(ObjectId checkout, Date paidAt) {
		ObjectId id = new ObjectId();
		mongo.getCollection(Collections.ORDERS).insertOne(new Document("_id", id).append("reference", id.toHexString())
			.append("checkoutId", checkout).append("paidAt", paidAt));
	}

	static Document move(String to, Date at) {
		return new Document("to", to).append("at", at);
	}

	void forget0024() {
		mongo.remove(Query.query(Criteria.where("name").is(ID)), SchemaMigration.class);
	}

	@Test
	void fillsTheDayOfTheChargeOnce() {
		ObjectId reservation = new ObjectId();
		mongo.getCollection(Collections.RESERVATIONS).insertOne(new Document("_id", reservation).append("reference", "MS-B-TEST01")
			.append("statusHistory", List.of(move("AWAITING_CONFIRMATION", STARTED), move("CONFIRMED", CHARGED),
					move("COMPLETED", LATER))));
		ObjectId checkout = new ObjectId();
		order(checkout, LATER);
		order(checkout, CHARGED);
		order(checkout, null);

		ObjectId booking = payment("BOOKING", reservation, "PARTIALLY_REFUNDED");
		ObjectId bought = payment("ORDER", checkout, "CAPTURED");
		ObjectId orphan = payment("ORDER", new ObjectId(), "REFUNDED");
		ObjectId tooLate = payment("ORDER", new ObjectId(), "REFUNDED");
		mongo.getCollection(Collections.PAYMENTS).updateOne(new Document("_id", tooLate),
				new Document("$set", new Document("refunds", List.of(new Document("at", CHARGED)))));
		ObjectId held = payment("BOOKING", new ObjectId(), "AUTHORIZED");
		ObjectId dated = payment("BOOKING", reservation, "CAPTURED");
		mongo.getCollection(Collections.PAYMENTS).updateOne(new Document("_id", dated),
				new Document("$set", new Document("capturedAt", LATER)));

		forget0024();
		assertThat(migrations.up(true).applied()).containsExactly(ID);
		assertThat(read(booking)).as("dry run writes nothing").doesNotContainKey("capturedAt");

		assertThat(migrations.up(false).applied()).containsExactly(ID);
		assertThat(read(booking)).containsEntry("capturedAt", CHARGED);
		assertThat(read(bought)).containsEntry("capturedAt", CHARGED);
		assertThat(read(orphan)).as("nothing better is known").containsEntry("capturedAt", STARTED);
		assertThat(read(tooLate)).as("refunded as soon as it was charged").containsEntry("capturedAt", CHARGED);
		assertThat(read(held)).as("never charged").doesNotContainKey("capturedAt");
		assertThat(read(dated)).as("already known").containsEntry("capturedAt", LATER);

		Document before = read(booking);
		forget0024();
		assertThat(migrations.up(false).ok()).as("a re-run is harmless").isTrue();
		assertThat(read(booking)).isEqualTo(before);
	}

	@Test
	void indexesWhatTheFiguresRead() {
		assertThat(indexNames(Collections.PAYMENTS)).contains("capturedAt", "refundedAt");
		assertThat(indexNames(Collections.EARNINGS)).contains("paidAt");
	}

	List<String> indexNames(String collection) {
		return mongo.getCollection(collection).listIndexes().map(d -> d.getString("name")).into(new ArrayList<>());
	}
}
