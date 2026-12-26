package ma.marocsphere.modules.payouts.services;

import java.util.List;
import java.util.Optional;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;
import ma.marocsphere.core.crypto.FieldCipher;
import ma.marocsphere.core.crypto.UnreadableValueException;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.payouts.models.Payout;
import ma.marocsphere.modules.payouts.models.Rib;
import org.bson.BsonType;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

/**
 * The RIBs as they are stored (launch plan P1.11, D-81): encrypted, each tied to its artisan or guide, with
 * the last 4 digits beside it for everyone who only sees it masked. Read whole only for staff who can make
 * payouts ({@code PAYOUTS_MANAGE}).
 */
@Component
public class PayoutRibs {

	private static final Logger log = LoggerFactory.getLogger(PayoutRibs.class);

	/** {@code done}: encrypted, or would be in a dry run. {@code unreadable}: left as they were. */
	public record Result(int done, int unreadable) {
	}

	private final FieldCipher cipher;
	private final MongoTemplate mongo;

	public PayoutRibs(FieldCipher cipher, MongoTemplate mongo) {
		this.cipher = cipher;
		this.mongo = mongo;
	}

	public String encrypt(String rib, ProviderType type, String beneficiaryId) {
		return cipher.encrypt(rib, owner(type.name(), beneficiaryId));
	}

	/** The whole RIB; empty when it cannot be read, which is logged with {@code where}, never the RIB. */
	public Optional<String> read(Payout.Account account, ProviderType type, String beneficiaryId, String where) {
		if (account.ribEncrypted() == null) {
			log.error("the RIB of {} cannot be read: none is stored", where);
			return Optional.empty();
		}
		try {
			return Optional.of(cipher.decrypt(account.ribEncrypted(), owner(type.name(), beneficiaryId)));
		}
		catch (UnreadableValueException ex) {
			log.error("the RIB of {} cannot be read: {}", where, ex.getMessage());
			return Optional.empty();
		}
	}

	/**
	 * Encrypts with the current key every RIB that is not yet: stored before P1.11, or under an old key.
	 * Running it again changes nothing. A document that changes meanwhile is left to its new value.
	 */
	public Result encryptAll(boolean dryRun) {
		Result accounts = encryptAll(Collections.PAYOUT_ACCOUNTS, "", dryRun);
		Result payouts = encryptAll(Collections.PAYOUTS, "account.", dryRun);
		return new Result(accounts.done() + payouts.done(), accounts.unreadable() + payouts.unreadable());
	}

	private Result encryptAll(String name, String prefix, boolean dryRun) {
		MongoCollection<Document> collection = mongo.getCollection(name);
		String clearField = prefix + "rib";
		String encryptedField = prefix + "ribEncrypted";
		int done = 0;
		int unreadable = 0;
		for (Document d : collection
			.find(Filters.or(Filters.type(clearField, BsonType.STRING), Filters.type(encryptedField, BsonType.STRING)))) {
			Document holder = prefix.isEmpty() ? d : d.get("account", Document.class);
			String clear = holder.getString("rib");
			String encrypted = holder.getString("ribEncrypted");
			if (clear == null && cipher.isCurrent(encrypted)) {
				continue;
			}
			String owner = owner(d.getString("beneficiaryType"), d.getObjectId("beneficiaryId").toHexString());
			String rib;
			try {
				rib = clear != null ? clear : cipher.decrypt(encrypted, owner);
			}
			catch (UnreadableValueException ex) {
				log.error("the RIB of {} {} cannot be read: {}", name, d.get("_id"), ex.getMessage());
				unreadable++;
				continue;
			}
			if (dryRun) {
				done++;
				continue;
			}
			Bson unchanged = clear != null ? Filters.eq(clearField, clear) : Filters.eq(encryptedField, encrypted);
			done += (int) collection.updateOne(Filters.and(Filters.eq("_id", d.get("_id")), unchanged),
					Updates.combine(List.of(Updates.set(encryptedField, cipher.encrypt(rib, owner)),
							Updates.set(prefix + "ribLast4", Rib.last4(rib)), Updates.unset(clearField),
							// A save begun with the old value is refused (optimistic lock).
							Updates.inc("version", 1L))))
				.getModifiedCount();
		}
		return new Result(done, unreadable);
	}

	private static String owner(String type, String beneficiaryId) {
		return type + ":" + beneficiaryId;
	}
}
