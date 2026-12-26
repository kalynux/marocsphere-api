package ma.marocsphere.core.database;

import static org.assertj.core.api.Assertions.assertThat;

import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.payouts.models.Payout;
import ma.marocsphere.modules.payouts.models.PayoutAccount;
import ma.marocsphere.modules.payouts.services.PayoutRibs;
import ma.marocsphere.support.ApiTest;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

/** Migration 0017: the RIBs stored before P1.11 are encrypted, in the accounts and in the payouts. */
class EncryptRibsMigrationTests extends ApiTest {

	static final String ID = "0017-encrypt-ribs";

	/** Saved before the check key was verified: kept as it is. */
	static final String RIB = "999000000000000000001234";

	@Autowired
	PayoutRibs ribs;

	final ObjectId artisanId = new ObjectId();

	void forget() {
		mongo.remove(Query.query(Criteria.where("name").is(ID)), SchemaMigration.class);
	}

	Document only(String collection) {
		return mongo.getCollection(collection).find().first();
	}

	@Test
	void readableRibsAreEncryptedOnce() {
		Document bank = new Document("holderName", "Fatima Zahra").append("bankName", "Banque").append("rib", RIB);
		mongo.getCollection(Collections.PAYOUT_ACCOUNTS)
			.insertOne(new Document(bank).append("beneficiaryType", "ARTISAN").append("beneficiaryId", artisanId)
				.append("version", 3L));
		mongo.getCollection(Collections.PAYOUTS)
			.insertOne(new Document("account", bank).append("beneficiaryType", "ARTISAN")
				.append("beneficiaryId", artisanId).append("reference", "MS-P-TEST22").append("version", 0L));

		forget();
		assertThat(migrations.up(true).applied()).containsExactly(ID);
		assertThat(only(Collections.PAYOUT_ACCOUNTS).getString("rib")).as("dry run writes nothing").isEqualTo(RIB);

		assertThat(migrations.up(false).applied()).containsExactly(ID);
		for (String collection : new String[] { Collections.PAYOUT_ACCOUNTS, Collections.PAYOUTS }) {
			assertThat(only(collection).toJson()).contains("Fatima Zahra").doesNotContain(RIB);
		}
		PayoutAccount account = mongo.findAll(PayoutAccount.class).getFirst();
		assertThat(ribs.read(account.snapshot(), ProviderType.ARTISAN, artisanId.toHexString(), "test")).contains(RIB);
		assertThat(account.getRibLast4()).isEqualTo("1234");
		assertThat(account.getVersion()).as("a save begun before is refused").isEqualTo(4L);
		Payout payout = mongo.findAll(Payout.class).getFirst();
		assertThat(ribs.read(payout.getAccount(), ProviderType.ARTISAN, artisanId.toHexString(), "test")).contains(RIB);

		Document before = only(Collections.PAYOUT_ACCOUNTS);
		forget();
		assertThat(migrations.up(false).ok()).isTrue();
		assertThat(only(Collections.PAYOUT_ACCOUNTS)).as("a re-run changes nothing").isEqualTo(before);
	}
}
