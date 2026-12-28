package ma.marocsphere.core.reminders;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.core.jobs.JobRuns;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/**
 * Sends each reminder once (launch plan P2.6, D-90). A module finds what is due and says which event tells
 * it; this keeps the record of what was sent, in the transaction that tells the event (its mail with it).
 * The one invitation to review goes through it too.
 *
 * <p>The record is a document of its own, never a mark on the booking or the order: a reminder must not
 * make the action it asks for fail on a write conflict (an order is saved after its parcel was booked). The
 * price: a reminder written in the same milliseconds as the action can still leave.
 */
@Service
public class Reminders {

	private static final Logger log = LoggerFactory.getLogger(Reminders.class);

	/** At most this many per kind and run; the next run takes the rest. */
	static final int BATCH = 200;

	private final MongoTemplate mongo;
	private final Transactions transactions;
	private final ApplicationEventPublisher events;

	public Reminders(MongoTemplate mongo, Transactions transactions, ApplicationEventPublisher events) {
		this.mongo = mongo;
		this.transactions = transactions;
		this.events = events;
	}

	/**
	 * When to remind: {@code lead} before the deadline, or half-way when the person had less than twice that,
	 * so that a reminder never comes right after what it reminds of.
	 */
	public static Instant timeBefore(Instant deadline, Duration lead, Instant since) {
		Instant usual = deadline.minus(lead);
		Instant halfway = since.plus(Duration.between(since, deadline).dividedBy(2));
		return usual.isAfter(halfway) ? usual : halfway;
	}

	/**
	 * @param due what may be reminded of, those already sent included
	 * @param key what each reminder is about, made of ids only: the same key is sent once, for ever
	 * @param event reads it again, and answers the event that tells the reminder, or nothing when it is no
	 * longer due
	 * @return how many were sent
	 */
	public <T> int send(Collection<T> due, Instant now, Function<T, String> key, Function<T, Optional<?>> event) {
		Map<String, T> waiting = new LinkedHashMap<>();
		due.forEach(item -> waiting.putIfAbsent(key.apply(item), item));
		if (waiting.isEmpty()) {
			return 0;
		}
		waiting.keySet().removeAll(mongo.find(Query.query(Criteria.where("_id").in(waiting.keySet())), Reminder.class)
			.stream()
			.map(Reminder::id)
			.collect(Collectors.toSet()));
		int sent = 0;
		for (Map.Entry<String, T> one : waiting.entrySet()) {
			if (sent == BATCH) {
				break;
			}
			try {
				if (transactions.write(() -> tell(one.getKey(), event.apply(one.getValue()), now))) {
					sent++;
				}
			}
			catch (RuntimeException ex) {
				log.warn("the reminder {} was not sent, the next run tries again: {}", one.getKey(), ex.toString());
				JobRuns.itemFailed(one.getKey(), ex);
			}
		}
		return sent;
	}

	private boolean tell(String key, Optional<?> event, Instant now) {
		if (event.isEmpty()) {
			return false;
		}
		mongo.insert(new Reminder(key, now));
		events.publishEvent(event.get());
		return true;
	}
}
