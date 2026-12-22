package ma.marocsphere.core.database;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;

import ma.marocsphere.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;
import org.springframework.util.ClassUtils;

/**
 * Applies {@link Migration}s in id order and records each attempt in {@code schema_migrations}.
 * Run it through the CLI ({@code java -jar app.jar migrate status|up [--dry-run]}), never at
 * application start-up: a migration is a deliberate step of a deploy, not a side effect of
 * restarting a container.
 */
@Component
public class MigrationRunner {

	private static final Logger log = LoggerFactory.getLogger(MigrationRunner.class);

	public enum Status {
		/** Never ran in this environment. */
		PENDING,
		/** Its newest run succeeded, and the code has not changed since. */
		APPLIED,
		/** Its newest run succeeded, but the code changed since: `up` runs it again. */
		CHANGED,
		/** Its newest run failed: `up` runs it again. */
		FAILED
	}

	public record Report(String id, String description, Status status, Instant lastRunAt) {
	}

	public record Result(List<String> applied, String failedId, String error) {
		public boolean ok() {
			return failedId == null;
		}
	}

	private final List<Migration> migrations;
	private final MongoTemplate mongo;
	private final String environment;

	@Autowired
	public MigrationRunner(ObjectProvider<Migration> migrations, MongoTemplate mongo, AppProperties app) {
		this(migrations.stream().toList(), mongo, app.environment());
	}

	/** For tests: run an explicit list of migrations. */
	public MigrationRunner(List<Migration> migrations, MongoTemplate mongo, String environment) {
		this.migrations = sortedAndUnique(migrations);
		this.mongo = mongo;
		this.environment = environment;
	}

	public List<Report> status() {
		Map<String, SchemaMigration> latest = latestRuns();
		List<Report> reports = new ArrayList<>();
		for (Migration m : migrations) {
			SchemaMigration last = latest.get(m.id());
			reports.add(new Report(m.id(), m.description(), statusOf(m, last), last == null ? null : last.appliedAt()));
		}
		return reports;
	}

	/**
	 * Runs every migration that is not {@code APPLIED}, in order. Stops at the first failure,
	 * because a later migration may depend on an earlier one. A dry run calls each migration with
	 * {@code dryRun = true} and records nothing in the ledger.
	 */
	public Result up(boolean dryRun) {
		Map<String, SchemaMigration> latest = latestRuns();
		List<String> applied = new ArrayList<>();
		for (Migration m : migrations) {
			if (statusOf(m, latest.get(m.id())) == Status.APPLIED) {
				continue;
			}
			log.info("{} {} — {}", dryRun ? "[dry-run]" : "Applying", m.id(), m.description());
			long start = System.nanoTime();
			try {
				m.apply(new Migration.Context(mongo, dryRun, LoggerFactory.getLogger(ClassUtils.getUserClass(m))));
				if (!dryRun) {
					record(m, start, SchemaMigration.Outcome.SUCCESS, null);
				}
				applied.add(m.id());
			}
			catch (RuntimeException ex) {
				log.error("Migration {} failed", m.id(), ex);
				if (!dryRun) {
					record(m, start, SchemaMigration.Outcome.FAILED, ex.toString());
				}
				return new Result(applied, m.id(), ex.toString());
			}
		}
		return new Result(applied, null, null);
	}

	private Status statusOf(Migration m, SchemaMigration last) {
		if (last == null) {
			return Status.PENDING;
		}
		if (last.outcome() == SchemaMigration.Outcome.FAILED) {
			return Status.FAILED;
		}
		return last.checksum().equals(checksum(m)) ? Status.APPLIED : Status.CHANGED;
	}

	/** Newest ledger row per migration id, for this environment only. */
	private Map<String, SchemaMigration> latestRuns() {
		Query query = new Query(Criteria.where("environment").is(environment))
			.with(Sort.by(Sort.Direction.DESC, "appliedAt"));
		Map<String, SchemaMigration> latest = new HashMap<>();
		for (SchemaMigration row : mongo.find(query, SchemaMigration.class)) {
			latest.putIfAbsent(row.name(), row);
		}
		return latest;
	}

	private void record(Migration m, long startNanos, SchemaMigration.Outcome outcome, String error) {
		long durationMs = (System.nanoTime() - startNanos) / 1_000_000;
		mongo.insert(new SchemaMigration(null, m.id(), checksum(m), environment, Instant.now(), whoAmI(), durationMs,
				outcome, error));
	}

	/** SHA-256 of the migration's compiled class: changes whenever its code changes. */
	static String checksum(Migration m) {
		Class<?> type = ClassUtils.getUserClass(m);
		String resource = type.getName().replace('.', '/') + ".class";
		try (InputStream in = type.getClassLoader().getResourceAsStream(resource)) {
			if (in == null) {
				throw new IllegalStateException("Cannot read " + resource);
			}
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(in.readAllBytes()));
		}
		catch (IOException | NoSuchAlgorithmException ex) {
			throw new IllegalStateException("Cannot fingerprint migration " + m.id(), ex);
		}
	}

	private static String whoAmI() {
		String host;
		try {
			host = InetAddress.getLocalHost().getHostName();
		}
		catch (IOException ex) {
			host = "unknown-host";
		}
		return System.getProperty("user.name", "unknown") + "@" + host;
	}

	private static List<Migration> sortedAndUnique(List<Migration> migrations) {
		Set<String> seen = new HashSet<>();
		for (Migration m : migrations) {
			if (!seen.add(m.id())) {
				throw new IllegalStateException("Two migrations share the id " + m.id());
			}
		}
		return migrations.stream().sorted(Comparator.comparing(Migration::id)).toList();
	}
}
