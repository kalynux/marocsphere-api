package ma.marocsphere.core.seed;

import java.time.Instant;
import java.util.Date;

import com.mongodb.client.model.UpdateOptions;
import com.mongodb.client.result.UpdateResult;
import org.bson.Document;
import org.slf4j.Logger;
import org.springframework.data.mongodb.core.MongoTemplate;

/**
 * What a {@link SeedSet} gets: the database, the dry-run flag, and the BCrypt hash of
 * {@code SEED_PASSWORD} that every seeded account logs in with.
 */
public final class SeedContext {

	private final MongoTemplate mongo;
	private final boolean dryRun;
	private final boolean staff;
	private final Logger log;
	private final String passwordHash;
	private final Date now;
	private int inserted;
	private int skipped;

	SeedContext(MongoTemplate mongo, boolean dryRun, boolean staff, Logger log, String passwordHash, Instant now) {
		this.mongo = mongo;
		this.dryRun = dryRun;
		this.staff = staff;
		this.log = log;
		this.passwordHash = passwordHash;
		this.now = Date.from(now);
	}

	/** The run's time: what {@link #insertIfAbsent} writes as {@code createdAt}. */
	public Date now() {
		return now;
	}

	public boolean dryRun() {
		return dryRun;
	}

	/** Whether staff accounts may be seeded: never on a server (D-201). */
	public boolean staff() {
		return staff;
	}

	public String passwordHash() {
		return passwordHash;
	}

	/**
	 * A value (a record of a model, e.g. a sustainability assessment) as the API itself would
	 * store it, so seeded data never drifts from what the code writes.
	 */
	public Document toDocument(Object value) {
		Document doc = new Document();
		mongo.getConverter().write(value, doc);
		doc.remove("_class");
		return doc;
	}

	/**
	 * Inserts {@code doc} (which must carry its {@code _id}) unless a document with that id
	 * already exists, in which case nothing changes, even if the existing one differs.
	 * Adds {@code createdAt} / {@code updatedAt}. Returns whether it was (or, in a dry run,
	 * would be) inserted.
	 */
	public boolean insertIfAbsent(String collection, Document doc) {
		return insertIfAbsent(collection, doc, now);
	}

	/** The same, for something that happened at {@code createdAt}: a past booking, an old review. */
	public boolean insertIfAbsent(String collection, Document doc, Date createdAt) {
		Object id = doc.get("_id");
		if (id == null) {
			throw new IllegalArgumentException("seed document without _id in " + collection);
		}
		Document filter = new Document("_id", id);
		boolean exists = mongo.getCollection(collection).countDocuments(filter) > 0;
		if (exists) {
			skipped++;
			return false;
		}
		if (dryRun) {
			log.info("would insert {} {}", collection, id);
			inserted++;
			return true;
		}
		Document fields = new Document(doc);
		fields.remove("_id");
		fields.put("createdAt", createdAt);
		fields.put("updatedAt", createdAt);
		// Upsert with $setOnInsert: if another run inserted it in between, this one is a no-op.
		UpdateResult result = mongo.getCollection(collection)
			.updateOne(filter, new Document("$setOnInsert", fields), new UpdateOptions().upsert(true));
		boolean didInsert = result.getUpsertedId() != null;
		if (didInsert) {
			inserted++;
		}
		else {
			skipped++;
		}
		return didInsert;
	}

	/** Gives a seeded document a field it does not have yet: one added to the model after a server was seeded. */
	public void setIfAbsent(String collection, Object id, String field, Object value) {
		Document filter = new Document("_id", id).append(field, null);
		if (dryRun) {
			log.info("would set {} of {} {} if absent", field, collection, id);
			return;
		}
		mongo.getCollection(collection)
			.updateOne(filter, new Document("$set", new Document(field, value)).append("$inc", new Document("version", 1L)));
	}

	/** Corrects a seeded document on a server seeded before, as long as nobody changed the wrong values since. */
	public void correct(String collection, Object id, Document wrong, Document right) {
		Document filter = new Document("_id", id);
		filter.putAll(wrong);
		if (dryRun) {
			log.info("would correct {} of {} {} if still {}", right, collection, id, wrong);
			return;
		}
		mongo.getCollection(collection)
			.updateOne(filter, new Document("$set", right).append("$inc", new Document("version", 1L)));
	}

	int inserted() {
		return inserted;
	}

	int skipped() {
		return skipped;
	}
}
