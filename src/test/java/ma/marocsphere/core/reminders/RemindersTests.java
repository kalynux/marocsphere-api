package ma.marocsphere.core.reminders;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.SchemaMigration;
import ma.marocsphere.support.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

/** Each reminder once, a failure alone, and migration 0023 (launch plan P2.6, D-90). */
class RemindersTests extends ApiTest {

	static final Instant NOW = Instant.parse("2027-03-01T08:00:00Z");

	@Autowired
	Reminders reminders;

	@Test
	void oneThatFailsIsTriedAgainAndDoesNotStopTheOthers() {
		int sent = reminders.send(List.of("a", "b", "c"), NOW, s -> "test:" + s, s -> {
			if (s.equals("b")) {
				throw new IllegalStateException("not this one");
			}
			return Optional.of("event " + s);
		});
		assertThat(sent).isEqualTo(2);
		assertThat(reminders.send(List.of("a", "b", "c"), NOW, s -> "test:" + s, s -> Optional.of("event " + s)))
			.as("only the one that failed")
			.isEqualTo(1);
	}

	@Test
	void whatIsNoLongerDueIsNotRecordedAsSent() {
		assertThat(reminders.send(List.of("a"), NOW, s -> "test:" + s, s -> Optional.empty())).isZero();
		assertThat(reminders.send(List.of("a"), NOW, s -> "test:" + s, s -> Optional.of("event"))).isEqualTo(1);
	}

	@Test
	void theNextRunTakesTheRestOfALongList() {
		List<Integer> many = IntStream.range(0, 201).boxed().toList();
		assertThat(reminders.send(many, NOW, i -> "test:" + i, i -> Optional.of("event"))).isEqualTo(200);
		assertThat(reminders.send(many, NOW, i -> "test:" + i, i -> Optional.of("event"))).isEqualTo(1);
	}

	@Test
	void theMigrationCreatesTheCollectionAndTheIndexAndMayRunTwice() {
		String id = "0023-reminders";
		mongo.dropCollection(Collections.REMINDERS);
		mongo.indexOps(Collections.RESERVATIONS).dropIndex("job_session");
		mongo.remove(Query.query(Criteria.where("name").is(id)), SchemaMigration.class);

		assertThat(migrations.up(true).applied()).containsExactly(id);
		assertThat(mongo.collectionExists(Collections.REMINDERS)).as("a dry run writes nothing").isFalse();
		assertThat(migrations.up(false).applied()).containsExactly(id);
		mongo.remove(Query.query(Criteria.where("name").is(id)), SchemaMigration.class);
		assertThat(migrations.up(false).ok()).isTrue();

		assertThat(mongo.collectionExists(Collections.REMINDERS)).isTrue();
		assertThat(mongo.indexOps(Collections.RESERVATIONS).getIndexInfo()).extracting(i -> i.getName())
			.contains("job_session");
	}
}
