package ma.marocsphere.core.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import com.mongodb.MongoException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

/** Who runs a change again when another write won, without a database. */
class TransactionsTests {

	private final Transactions transactions = new Transactions(new NoDatabase());

	@Test
	void aLostWriteRunsAgain() {
		AtomicInteger runs = new AtomicInteger();
		assertThat(transactions.writeAgainOnConflict(() -> {
			if (runs.incrementAndGet() < 3) {
				throw conflict();
			}
			return "saved";
		})).isEqualTo("saved");
		assertThat(runs).hasValue(3);
	}

	@Test
	void insideAnotherTransactionOnlyTheWholeRunsAgain() {
		AtomicInteger whole = new AtomicInteger();
		AtomicInteger part = new AtomicInteger();
		assertThat(transactions.writeAgainOnConflict(() -> {
			whole.incrementAndGet();
			return transactions.writeAgainOnConflict(() -> {
				if (part.incrementAndGet() == 1) {
					throw conflict();
				}
				return "saved";
			});
		})).isEqualTo("saved");
		assertThat(part).as("once per run of the whole").hasValue(2);
		assertThat(whole).hasValue(2);
	}

	@Test
	void insideAPlainWriteTheConflictIsToldAtOnce() {
		AtomicInteger part = new AtomicInteger();
		assertThatThrownBy(() -> transactions.write(() -> transactions.writeAgainOnConflict(() -> {
			part.incrementAndGet();
			throw conflict();
		}))).isInstanceOf(OptimisticLockingFailureException.class);
		assertThat(part).hasValue(1);
	}

	private static RuntimeException conflict() {
		return new MongoException(112, "WriteConflict");
	}

	/** Begins and ends transactions that write nowhere. */
	private static class NoDatabase extends AbstractPlatformTransactionManager {

		private final transient ThreadLocal<AtomicBoolean> active = ThreadLocal.withInitial(AtomicBoolean::new);

		@Override
		protected Object doGetTransaction() {
			return active.get();
		}

		@Override
		protected boolean isExistingTransaction(Object transaction) {
			return ((AtomicBoolean) transaction).get();
		}

		@Override
		protected void doBegin(Object transaction, TransactionDefinition definition) {
			((AtomicBoolean) transaction).set(true);
		}

		@Override
		protected void doCommit(DefaultTransactionStatus status) {
		}

		@Override
		protected void doRollback(DefaultTransactionStatus status) {
		}

		@Override
		protected void doSetRollbackOnly(DefaultTransactionStatus status) {
		}

		@Override
		protected void doCleanupAfterCompletion(Object transaction) {
			((AtomicBoolean) transaction).set(false);
		}
	}
}
