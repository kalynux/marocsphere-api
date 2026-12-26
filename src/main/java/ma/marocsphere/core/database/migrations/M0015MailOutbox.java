package ma.marocsphere.core.database.migrations;

import java.time.Duration;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/**
 * The outbox of the mails (launch plan P1.1, D-79): one mail per event and recipient; the job takes
 * the due ones, oldest first; a closed account's are deleted; a TTL index deletes a record 90 days
 * after the mail was sent or given up (a mail still waiting has no {@code finishedAt}).
 */
@Component
public class M0015MailOutbox implements Migration {

	@Override
	public String id() {
		return "0015-mail-outbox";
	}

	@Override
	public String description() {
		return "the outbox of the mails has no indexes: an event could send twice, and records would stay for good";
	}

	@Override
	public void apply(Context ctx) {
		List<Index> indexes = List.of(
				new Index().on("eventKey", Sort.Direction.ASC).on("recipient", Sort.Direction.ASC).unique()
					.named("event_recipient_unique"),
				new Index().on("status", Sort.Direction.ASC).on("nextAttemptAt", Sort.Direction.ASC).named("due"),
				new Index().on("recipientUserId", Sort.Direction.ASC).named("user"),
				new Index().on("finishedAt", Sort.Direction.ASC).expire(Duration.ofDays(90)).named("finishedAt_ttl"));
		for (Index index : indexes) {
			if (ctx.dryRun()) {
				ctx.log().info("would create {} {} on {}", index.getIndexKeys(), index.getIndexOptions(),
						Collections.MAIL_OUTBOX);
				continue;
			}
			ctx.mongo().indexOps(Collections.MAIL_OUTBOX).createIndex(index);
		}
	}
}
