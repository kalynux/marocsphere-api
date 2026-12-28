package ma.marocsphere.core.jobs;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;

import ma.marocsphere.config.AppProperties;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.monitoring.ErrorTracking;
import ma.marocsphere.support.ApiTest;
import ma.marocsphere.support.MovingClock;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Every job records its runs, and a late one is told (P1.13, D-85). */
@Import(MovingClock.Config.class)
@ExtendWith(OutputCaptureExtension.class)
class JobsTests extends ApiTest {

	@Autowired
	ApplicationContext context;

	@Autowired
	JobRuns runs;

	@Autowired
	ErrorTracking errors;

	@Autowired
	MovingClock clock;

	@Autowired
	AppProperties app;

	@BeforeEach
	void now() {
		clock.reset();
	}

	private JobRun of(Job job) {
		return mongo.findById(job.lock(), JobRun.class);
	}

	/** The scheduled methods of the application, by the name of their lock. */
	private Map<String, Runnable> scheduled() {
		Map<String, Runnable> found = new TreeMap<>();
		for (Object bean : context.getBeansWithAnnotation(Component.class).values()) {
			for (Method m : AopUtils.getTargetClass(bean).getDeclaredMethods()) {
				if (!m.isAnnotationPresent(Scheduled.class)) {
					continue;
				}
				assertThat(m.isAnnotationPresent(SchedulerLock.class)).as("%s has a lock", m).isTrue();
				found.put(m.getAnnotation(SchedulerLock.class).name(), () -> {
					try {
						m.invoke(bean);
					}
					catch (ReflectiveOperationException ex) {
						throw new IllegalStateException(ex);
					}
				});
			}
		}
		return found;
	}

	@Test
	void everyScheduledJobIsListedAndRecordsItsRun() {
		Map<String, Runnable> scheduled = scheduled();
		assertThat(scheduled.keySet()).containsExactlyInAnyOrderElementsOf(
				Arrays.stream(Job.values()).filter(job -> !job.outsideTheApi()).map(Job::lock).toList());

		scheduled.forEach((lock, job) -> {
			job.run();
			JobRun run = mongo.findById(lock, JobRun.class);
			assertThat(run).as(lock).isNotNull();
			assertThat(run.lastStartedAt()).as(lock).isEqualTo(clock.instant());
			assertThat(run.lastSuccessAt()).as(lock).isEqualTo(clock.instant());
			assertThat(run.lastFailureAt()).as(lock).isNull();
		});
		assertThat(mongo.getCollection(Collections.JOB_RUNS).countDocuments()).isEqualTo(scheduled.size());
	}

	@Test
	void aRunThatStopsOnAnErrorIsAFailure(CapturedOutput output) {
		runs.run(Job.MAIL_SEND, () -> {
			throw new IllegalStateException("made to fail");
		});
		assertThat(of(Job.MAIL_SEND).lastFailureAt()).isEqualTo(clock.instant());
		assertThat(of(Job.MAIL_SEND).lastSuccessAt()).isNull();
		assertThat(of(Job.MAIL_SEND).watchedSince()).isEqualTo(clock.instant());
		assertThat(output).contains("ERROR").contains("a job stopped on an error").contains("made to fail");
	}

	@Test
	void anItemThatCouldNotBeDoneMakesTheRunAFailureAndTheOthersAreStillDone(CapturedOutput output) {
		runs.run(Job.BOOKINGS_EXPIRE_UNPAID, () -> {
			JobRuns.itemFailed("BK-1", new AppException(ErrorCode.PAYMENT_UNAVAILABLE));
			JobRuns.itemFailed("BK-2", new IllegalStateException("other"));
		});
		assertThat(of(Job.BOOKINGS_EXPIRE_UNPAID).lastFailureAt()).isEqualTo(clock.instant());
		assertThat(of(Job.BOOKINGS_EXPIRE_UNPAID).lastSuccessAt()).isNull();
		assertThat(output).contains("could not do 2 of its items, the first one BK-1");
	}

	@Test
	void anErrorOfTheProgramItselfIsAFailureToo(CapturedOutput output) {
		runs.run(Job.MAIL_SEND, () -> {
			throw new NoClassDefFoundError("missing");
		});
		assertThat(of(Job.MAIL_SEND).lastFailureAt()).isEqualTo(clock.instant());
		assertThat(output).contains("a job stopped on an error");
	}

	@Test
	void aRunThatOnlyWaitsForAServiceIsNoSuccess() {
		runs.run(Job.MAIL_SEND, JobRuns::onlyWaiting);
		assertThat(of(Job.MAIL_SEND).lastSuccessAt()).isNull();
		assertThat(of(Job.MAIL_SEND).lastFailureAt()).isNull();
	}

	/** The failure was told already: "late" is for a job that no longer runs to its end. */
	@Test
	void aJobThatKeepsFailingIsNotLateAsWell(CapturedOutput output) {
		JobCheck check = new JobCheck(mongo, errors, clock, app);
		allSucceed();
		clock.forward(Duration.ofMinutes(25));
		runs.run(Job.MAIL_SEND, () -> JobRuns.itemFailed("mail 1", new IllegalStateException("server away")));
		check.check(clock.instant());
		assertThat(output).doesNotContain("a job is late");
		clock.forward(Duration.ofMinutes(21));
		check.check(clock.instant());
		assertThat(output).contains("a job is late");
	}

	@Test
	void anItemSomebodyChangedMeanwhileIsNoFailure() {
		runs.run(Job.BOOKINGS_EXPIRE_UNPAID, () -> {
			JobRuns.itemFailed("BK-1", new AppException(ErrorCode.CONFLICT));
			JobRuns.itemFailed("BK-2", new AppException(ErrorCode.BOOKING_INVALID_STATUS));
			JobRuns.itemFailed("BK-3", new OptimisticLockingFailureException("changed"));
		});
		assertThat(of(Job.BOOKINGS_EXPIRE_UNPAID).lastSuccessAt()).isEqualTo(clock.instant());
		assertThat(of(Job.BOOKINGS_EXPIRE_UNPAID).lastFailureAt()).isNull();
	}

	/** Records that no rule can handle, met by the real jobs: before P1.13 such a run looked successful. */
	@Test
	void theRealJobsReportTheItemsTheyCouldNotDo() {
		java.util.Date past = java.util.Date.from(clock.instant().minus(Duration.ofDays(1)));
		mongo.getCollection(Collections.RESERVATIONS)
			.insertOne(new Document("status", "PENDING_PAYMENT").append("reference", "BK-X").append("paymentDueBy", past));
		mongo.getCollection(Collections.ORDERS)
			.insertOne(new Document("status", "TO_SHIP").append("reference", "OR-X").append("shipBy", past));
		mongo.getCollection(Collections.SHIPMENTS).insertOne(new Document("status", "IN_TRANSIT").append("trackingNumber", "T-X"));
		// Owed to an artisan who does not exist.
		mongo.getCollection(Collections.EARNINGS)
			.insertOne(new Document("status", "RELEASED").append("beneficiaryType", "ARTISAN")
				.append("beneficiaryId", new ObjectId())
				.append("currency", "MAD")
				.append("net", 100L));

		Map<String, Runnable> scheduled = scheduled();
		for (Job job : new Job[] { Job.BOOKINGS_EXPIRE_UNPAID, Job.ORDERS_CANCEL_UNSHIPPED, Job.SHIPMENTS_TRACK,
				Job.PAYOUTS_PREPARE }) {
			scheduled.get(job.lock()).run();
			assertThat(of(job).lastFailureAt()).as(job.lock()).isEqualTo(clock.instant());
			assertThat(of(job).lastSuccessAt()).as(job.lock()).isNull();
		}
	}

	private static int count(CapturedOutput output, String text) {
		return output.toString().split(java.util.regex.Pattern.quote(text), -1).length - 1;
	}

	private void allSucceed() {
		Arrays.stream(Job.values()).forEach(runs::succeeded);
	}

	@Test
	void aJobWithoutSuccessForTooLongIsToldOnceADayUntilItWorksAgain(CapturedOutput output) {
		String late = "a job is late: last ended ";
		JobCheck check = new JobCheck(mongo, errors, clock, app);
		allSucceed();

		clock.forward(Duration.ofMinutes(19));
		check.check(clock.instant());
		assertThat(output).doesNotContain(late);

		// Only the mails are late: every other job has more patience.
		clock.forward(Duration.ofMinutes(2));
		check.check(clock.instant());
		check.check(clock.instant());
		assertThat(count(output, late)).isEqualTo(1);

		runs.succeeded(Job.MAIL_SEND);
		check.check(clock.instant());
		clock.forward(Duration.ofMinutes(21));
		check.check(clock.instant());
		// Told again: the mails are late a second time, and the jobs of every five minutes for the first time.
		assertThat(count(output, late)).isEqualTo(1 + 1 + 3);
	}

	@Test
	void aJobThatNeverRanIsLateToo(CapturedOutput output) {
		JobCheck check = new JobCheck(mongo, errors, clock, app);
		check.check(clock.instant());
		clock.forward(Duration.ofDays(1));
		check.check(clock.instant());
		assertThat(output).contains("a job is late: last ended never");
	}

	@Test
	void afterAStopTheJobsHaveTimeToCatchUp(CapturedOutput output) {
		allSucceed();
		clock.forward(Duration.ofHours(10));
		JobCheck afterTheStart = new JobCheck(mongo, errors, clock, app);
		afterTheStart.check(clock.instant());
		// Ten hours can hold a payout day, which does not come back by itself.
		assertThat(output.toString().replaceAll("(?m)^.*last ended .*expected again before \\d{4}-\\d{2}-(01|15)T.*$", ""))
			.doesNotContain("a job is late");
	}

	@Test
	void payoutsAreLateAnHourAfterTheirDayEvenIfTheApiWasDown() {
		// In Moroccan time: what it is in UTC depends on the age of Java's time zone data.
		ZoneId morocco = ZoneId.of("Africa/Casablanca");
		Instant success = LocalDateTime.parse("2026-12-15T07:05").atZone(morocco).toInstant();
		Instant lateAt = Job.PAYOUTS_PREPARE.lateAt(success);
		assertThat(lateAt.atZone(morocco).toLocalDateTime()).hasToString("2027-01-01T08:00");
		assertThat(Job.PAYOUTS_PREPARE.catchesUp()).isFalse();
	}

	@Test
	void staffWhoPrepareThePayoutsThemselvesDoTheJob() throws Exception {
		postAs(user(Role.SUPER_ADMIN), "/api/admin/payouts/run", null)
			.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
		assertThat(of(Job.PAYOUTS_PREPARE).lastSuccessAt()).isEqualTo(clock.instant());
	}

	/** What the backup container writes (deploy/backup/backup.sh), field for field. */
	private void backup(String moment) {
		mongo.getCollection(Collections.JOB_RUNS)
			.updateOne(new Document("_id", "database-backup"),
					new Document("$set", new Document(moment, java.util.Date.from(clock.instant()))),
					new com.mongodb.client.model.UpdateOptions().upsert(true));
	}

	private JobCheck onTheServer() {
		return new JobCheck(mongo, errors, clock, new AppProperties("preview"));
	}

	@Test
	void aBackupThatFailedIsToldAtOnceAndOnceADayUntilOneIsMade(CapturedOutput output) {
		String failed = "a job outside the API failed at ";
		allSucceed();
		JobCheck check = onTheServer();
		clock.forward(Duration.ofMinutes(1));
		backup("lastFailureAt");
		check.check(clock.instant());
		check.check(clock.instant());
		assertThat(count(output, failed)).isEqualTo(1);
		clock.forward(Duration.ofDays(1));
		check.check(clock.instant());
		assertThat(count(output, failed)).isEqualTo(2);

		clock.forward(Duration.ofMinutes(30));
		backup("lastSuccessAt");
		check.check(clock.instant());
		assertThat(count(output, failed)).isEqualTo(2);
		clock.forward(Duration.ofMinutes(30));
		backup("lastFailureAt");
		check.check(clock.instant());
		assertThat(count(output, failed)).isEqualTo(3);
	}

	/** The API is deployed often: a new start must not give the backup another day. */
	@Test
	void aMissingBackupIsLateAfter26HoursEvenIfTheApiJustStarted(CapturedOutput output) {
		Instant made = clock.instant();
		backup("lastSuccessAt");
		String late = "a job is late: last ended " + made;
		clock.forward(Duration.ofHours(25));
		onTheServer().check(clock.instant());
		assertThat(output).doesNotContain(late);

		clock.forward(Duration.ofHours(2));
		JobCheck check = onTheServer();
		check.check(clock.instant());
		// The whole server may have been away: the backup that was missed is being made.
		assertThat(output).doesNotContain(late);
		clock.forward(Duration.ofMinutes(61));
		check.check(clock.instant());
		assertThat(output).contains(late);
	}

	@Test
	void aBackupThatWasNeverSetUpIsLateToo(CapturedOutput output) {
		JobCheck check = onTheServer();
		check.check(clock.instant());
		allSucceedButTheBackup();
		clock.forward(Duration.ofHours(25));
		allSucceedButTheBackup();
		check.check(clock.instant());
		assertThat(output).doesNotContain("a job is late");
		clock.forward(Duration.ofHours(1));
		allSucceedButTheBackup();
		check.check(clock.instant());
		assertThat(count(output, "a job is late: last ended never")).isEqualTo(1);
	}

	/** Nobody makes backups on a laptop. */
	@Test
	void backupsAreOnlyExpectedOnAServer(CapturedOutput output) {
		JobCheck check = new JobCheck(mongo, errors, clock, app);
		check.check(clock.instant());
		backup("lastFailureAt");
		clock.forward(Duration.ofDays(3));
		allSucceedButTheBackup();
		check.check(clock.instant());
		assertThat(output).doesNotContain("a job is late").doesNotContain("a job outside the API failed");
	}

	private void allSucceedButTheBackup() {
		Arrays.stream(Job.values()).filter(job -> !job.outsideTheApi()).forEach(runs::succeeded);
	}
}
