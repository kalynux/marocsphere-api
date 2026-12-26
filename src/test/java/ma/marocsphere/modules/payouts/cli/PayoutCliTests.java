package ma.marocsphere.modules.payouts.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Base64;
import java.util.List;

import ma.marocsphere.config.EncryptionProperties;
import ma.marocsphere.core.crypto.FieldCipher;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.payouts.models.Payout;
import ma.marocsphere.modules.payouts.models.PayoutAccount;
import ma.marocsphere.modules.payouts.services.PayoutRibs;
import ma.marocsphere.support.ApiTest;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;

/** {@code payouts encrypt-ribs}: the step that lets the encryption key change (P1.11, D-81). */
class PayoutCliTests extends ApiTest {

	static final String OLD = Base64.getEncoder().encodeToString("the-old-key-of-32-bytes-in-tests".getBytes());
	static final String NEW = Base64.getEncoder().encodeToString("the-new-key-of-32-bytes-in-tests".getBytes());
	static final String RIB = "999000000000000000000170";

	final String artisanId = new ObjectId().toHexString();

	PayoutRibs with(String key, String... oldKeys) {
		return new PayoutRibs(new FieldCipher(new EncryptionProperties(key, List.of(oldKeys))), mongo);
	}

	void account(String type, String id, String field, String value) {
		mongo.getCollection(Collections.PAYOUT_ACCOUNTS)
			.insertOne(new Document("beneficiaryType", type).append("beneficiaryId", new ObjectId(id))
				.append("holderName", "F Z").append("version", 0L).append("ribLast4", "0170").append(field, value));
	}

	PayoutAccount saved() {
		return mongo.findAll(PayoutAccount.class).getFirst();
	}

	@Test
	void afterTheCommandTheOldKeyIsNoLongerNeeded() {
		account("ARTISAN", artisanId, "ribEncrypted", with(OLD).encrypt(RIB, ProviderType.ARTISAN, artisanId));

		mongo.getCollection(Collections.PAYOUTS)
			.insertOne(new Document("beneficiaryType", "ARTISAN").append("beneficiaryId", new ObjectId(artisanId))
				.append("version", 0L).append("account", new Document("holderName", "F Z").append("ribLast4", "0170")
					.append("ribEncrypted", with(OLD).encrypt(RIB, ProviderType.ARTISAN, artisanId))));

		assertThat(PayoutCli.encryptRibs(with(NEW, OLD), true)).isZero();
		assertThat(with(NEW).read(saved().snapshot(), ProviderType.ARTISAN, artisanId, "test")).as("dry run").isEmpty();

		assertThat(PayoutCli.encryptRibs(with(NEW, OLD), false)).isZero();
		assertThat(with(NEW).read(saved().snapshot(), ProviderType.ARTISAN, artisanId, "test")).contains(RIB);
		assertThat(with(NEW).read(mongo.findAll(Payout.class).getFirst().getAccount(), ProviderType.ARTISAN, artisanId,
				"test")).as("the copy a payout keeps").contains(RIB);
		String stored = saved().getRibEncrypted();
		assertThat(PayoutCli.encryptRibs(with(NEW), false)).isZero();
		assertThat(saved().getRibEncrypted()).as("nothing left to do").isEqualTo(stored);
	}

	/** Saved by the previous version of the API between the migration and the deploy. */
	@Test
	void aReadableRibLeftBehindIsEncryptedToo() {
		account("ARTISAN", artisanId, "rib", RIB);
		assertThat(PayoutCli.encryptRibs(with(NEW), false)).isZero();
		assertThat(mongo.getCollection(Collections.PAYOUT_ACCOUNTS).find().first().toJson()).doesNotContain(RIB);
		assertThat(with(NEW).read(saved().snapshot(), ProviderType.ARTISAN, artisanId, "test")).contains(RIB);
	}

	/** The old key was forgotten: the command says so, and still does the others. */
	@Test
	void aRibItCannotReadIsLeftAloneAndReported() {
		String unread = with(OLD).encrypt(RIB, ProviderType.ARTISAN, artisanId);
		account("ARTISAN", artisanId, "ribEncrypted", unread);
		String guideId = new ObjectId().toHexString();
		account("GUIDE", guideId, "rib", RIB);
		assertThat(PayoutCli.encryptRibs(with(NEW), false)).isEqualTo(1);
		assertThat(saved().getRibEncrypted()).isEqualTo(unread);
		assertThat(with(NEW).read(mongo.findAll(PayoutAccount.class).get(1).snapshot(), ProviderType.GUIDE, guideId,
				"test")).contains(RIB);
	}

	@Test
	void anythingElseIsWrongUsage() {
		assertThat(PayoutCli.parse(new String[] { "encrypt-ribs" })).isFalse();
		assertThat(PayoutCli.parse(new String[] { "encrypt-ribs", "--dry-run" })).isTrue();
		for (String[] wrong : new String[][] { {}, { "encrypt" }, { "encrypt-ribs", "--now" },
				{ "encrypt-ribs", "--dry-run", "more" } }) {
			assertThat(PayoutCli.parse(wrong)).isNull();
		}
	}
}
