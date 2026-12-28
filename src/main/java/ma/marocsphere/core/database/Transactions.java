package ma.marocsphere.core.database;

import java.util.function.Supplier;

import com.mongodb.MongoException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * A change and what is written with it (its mails, D-79), in one transaction: all of it is saved, or
 * none is.
 *
 * <p>Inside a transaction MongoDB refuses a second write of the same document with an error of its own,
 * before Spring Data can compare the versions. Both cases mean the same thing to a caller, so both
 * come out as {@link OptimisticLockingFailureException}.
 */
@Component
public class Transactions {

	private static final int WRITE_CONFLICT = 112;

	private static final int MAX_ATTEMPTS = 10;

	private final TransactionTemplate tx;

	public Transactions(PlatformTransactionManager transactionManager) {
		this.tx = new TransactionTemplate(transactionManager);
	}

	/** @throws OptimisticLockingFailureException when someone else changed the same document meanwhile */
	public <T> T write(Supplier<T> change) {
		try {
			return tx.execute(status -> change.get());
		}
		catch (OptimisticLockingFailureException ex) {
			throw ex;
		}
		catch (RuntimeException ex) {
			if (isWriteConflict(ex)) {
				throw new OptimisticLockingFailureException("another write of the same document won", ex);
			}
			throw ex;
		}
	}

	/**
	 * The same, for a change that does not depend on what the caller read before (an atomic update): it
	 * runs again when it loses. {@code change} may run several times, so it only writes to the database. Inside
	 * another transaction it runs once: MongoDB ends that whole transaction, so only its owner can run it again.
	 */
	public <T> T writeAgainOnConflict(Supplier<T> change) {
		if (TransactionSynchronizationManager.isActualTransactionActive()) {
			return write(change);
		}
		for (int attempt = 1;; attempt++) {
			try {
				return write(change);
			}
			catch (OptimisticLockingFailureException ex) {
				if (attempt == MAX_ATTEMPTS) {
					throw ex;
				}
				pause(attempt);
			}
		}
	}

	private static boolean isWriteConflict(Throwable ex) {
		for (Throwable t = ex; t != null; t = t.getCause()) {
			if (t instanceof MongoException m && m.getCode() == WRITE_CONFLICT) {
				return true;
			}
		}
		return false;
	}

	private static void pause(int attempt) {
		try {
			Thread.sleep(10L * attempt);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("interrupted while waiting to write again", ex);
		}
	}
}
