package ma.marocsphere.core.database.migrations;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/**
 * Reminders (launch plan P2.6, D-90): the confirmed sessions of tomorrow are found by {@code status} and
 * {@code startAt}. {@code reminders} is created empty: it is written inside transactions. The other
 * deadlines have had their index since {@code 0006} and {@code 0014}.
 */
@Component
public class M0023Reminders implements Migration {

	@Override
	public String id() {
		return "0023-reminders";
	}

	@Override
	public String description() {
		return "each run of the reminders reads all the confirmed bookings; the collection reminders does not exist";
	}

	@Override
	public void apply(Context ctx) {
		Index sessions = new Index().on("status", Sort.Direction.ASC).on("startAt", Sort.Direction.ASC)
			.named("job_session");
		boolean missing = !ctx.mongo().collectionExists(Collections.REMINDERS);
		if (ctx.dryRun()) {
			ctx.log().info("would create {} on {}{}", sessions.getIndexKeys(), Collections.RESERVATIONS,
					missing ? " and the collection " + Collections.REMINDERS : "");
			return;
		}
		ctx.mongo().indexOps(Collections.RESERVATIONS).createIndex(sessions);
		if (missing) {
			ctx.mongo().createCollection(Collections.REMINDERS);
		}
	}
}
