package ma.marocsphere.modules.payouts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.notifications.models.Notification;
import ma.marocsphere.modules.notifications.models.NotificationKind;
import ma.marocsphere.modules.payments.models.PaymentStatus;
import ma.marocsphere.modules.payouts.jobs.EarningJobs;
import ma.marocsphere.modules.payouts.models.Earning;
import ma.marocsphere.modules.payouts.models.EarningStatus;
import ma.marocsphere.modules.payouts.models.Payout;
import ma.marocsphere.modules.payouts.services.EarningService;
import ma.marocsphere.modules.payouts.services.PayoutRibs;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.TestUsers;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

/**
 * The earnings ledger and payouts (3.12, ADR-002 D-8, D-67): what a closed booking earns its
 * provider, how refunds change it, and how the team pays it out.
 */
class PayoutTests extends BookingApiTest {

	static final String RIB = "999000000000000000000170";

	@Autowired
	EarningService earningService;

	@Autowired
	EarningJobs jobs;

	@Autowired
	PayoutRibs ribs;

	User superAdmin;

	User admin;

	String artisanId;

	@BeforeEach
	void staff() {
		superAdmin = user(Role.SUPER_ADMIN);
		admin = user(Role.ADMIN);
		artisanId = artisans.findByUserId(artisan.getId()).orElseThrow().getId();
	}

	/** A 2-person workshop (2 × 200 MAD), accepted, over an hour ago and completed. */
	String completedWorkshop() throws Exception {
		String id = confirmedWorkshop();
		Instant end = Instant.now().minus(1, ChronoUnit.HOURS);
		shift(id, end.minus(2, ChronoUnit.HOURS), end);
		postAs(artisan, "/api/artisan/reservations/" + id + "/complete", null).andExpect(status().isOk());
		return id;
	}

	List<Earning> earningsOf(String reservationId) {
		return mongo.find(Query.query(Criteria.where("reservationId").is(reservationId)), Earning.class);
	}

	Earning earningOf(String reservationId) {
		List<Earning> list = earningsOf(reservationId);
		assertThat(list).hasSize(1);
		return list.getFirst();
	}

	void releaseAll() {
		earningService.release(Instant.now().plus(30, ChronoUnit.DAYS));
	}

	void addAccount() throws Exception {
		putAs(artisan, "/api/artisan/payout-account", """
				{"holderName":"Fatima Zahra","bankName":"Banque test","rib":"999 000 000 000 000 000 000 170",
				 "currentPassword":"%s"}""".formatted(TestUsers.PASSWORD)).andExpect(status().isOk());
	}

	List<NotificationKind> kinds(User u) {
		return mongo.find(Query.query(Criteria.where("userId").is(u.getId())), Notification.class)
			.stream()
			.map(Notification::getKind)
			.toList();
	}

	String createPayout() throws Exception {
		return read(postAs(superAdmin, "/api/admin/payouts",
				"{\"beneficiaryType\":\"ARTISAN\",\"beneficiaryId\":\"%s\"}".formatted(artisanId))
			.andExpect(status().isCreated()), "$.data.id");
	}

	// ── Earnings ─────────────────────────────────────────────────────────────

	@Test
	void aCompletedBookingEarnsItsPriceLessTheCommissionHeldUntilAfterTheSession() throws Exception {
		String id = completedWorkshop();
		Earning e = earningOf(id);
		assertThat(e.getGross()).isEqualTo(40_000L);
		assertThat(e.getCommission()).isEqualTo(2_000L);
		assertThat(e.getNet()).isEqualTo(38_000L);
		assertThat(e.getStatus()).isEqualTo(EarningStatus.HELD);
		assertThat(e.getBeneficiaryId()).isEqualTo(artisanId);
		assertThat(e.getHoldUntil()).isEqualTo(reservation(id).getEndAt().plus(7, ChronoUnit.DAYS));

		assertThat(earningService.release(Instant.now())).isZero();
		assertThat(earningService.release(e.getHoldUntil())).isEqualTo(1);
		assertThat(earningOf(id).getStatus()).isEqualTo(EarningStatus.RELEASED);

		getAs(artisan, "/api/artisan/earnings").andExpect(status().isOk())
			.andExpect(jsonPath("$.meta.total").value(1))
			.andExpect(jsonPath("$.data[0].net").value(38_000))
			.andExpect(jsonPath("$.data[0].reference").value(reservation(id).getReference()));
		getAs(artisan, "/api/artisan/earnings/summary").andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0].currency").value("MAD"))
			.andExpect(jsonPath("$.data[0].available").value(38_000))
			.andExpect(jsonPath("$.data[0].held").value(0));
		getAs(guide, "/api/guide/earnings").andExpect(status().isOk()).andExpect(jsonPath("$.meta.total").value(0));
	}

	@Test
	void aNoShowAndALateCancellationKeepTheMoneyForTheProvider() throws Exception {
		String noShow = confirmedWorkshop();
		Instant end = Instant.now().minusSeconds(60);
		shift(noShow, end.minus(2, ChronoUnit.HOURS), end);
		postAs(artisan, "/api/artisan/reservations/" + noShow + "/no-show", null).andExpect(status().isOk());
		assertThat(earningOf(noShow).getNet()).isEqualTo(38_000L);

		String late = confirmedWorkshop();
		Instant start = Instant.now().plus(10, ChronoUnit.HOURS);
		shift(late, start, start.plus(2, ChronoUnit.HOURS));
		postAs(client, "/api/client/reservations/" + late + "/cancel", null).andExpect(status().isOk());
		assertThat(earningOf(late).getGross()).isEqualTo(40_000L);
	}

	@Test
	void aRefundedOrUnchargedBookingEarnsNothing() throws Exception {
		String inTime = confirmedWorkshop();
		postAs(client, "/api/client/reservations/" + inTime + "/cancel", null).andExpect(status().isOk());
		assertThat(earningsOf(inTime)).isEmpty();

		String unpaid = bookAndPay(client, "WORKSHOP", productId, at("09:00"), 1, null);
		postAs(client, "/api/client/reservations/" + unpaid + "/cancel", null).andExpect(status().isOk());
		assertThat(earningsOf(unpaid)).isEmpty();
	}

	@Test
	void theHourlyJobRecordsAnEarningItsEventMissed() throws Exception {
		String id = completedWorkshop();
		mongo.remove(Query.query(Criteria.where("reservationId").is(id)), Earning.class);
		assertThat(earningService.catchUp(Instant.now())).isEqualTo(1);
		assertThat(earningOf(id).getNet()).isEqualTo(38_000L);
		assertThat(earningService.catchUp(Instant.now())).isZero();
	}

	// ── Refunds ──────────────────────────────────────────────────────────────

	@Test
	void anAdminRefundLowersTheEarningAndTellsTheClient() throws Exception {
		String id = completedWorkshop();
		postAs(admin, "/api/admin/reservations/" + id + "/refund", "{\"amount\":10000,\"reason\":\"Late start\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.refundAmount").value(10_000));
		assertThat(paymentOf(id).getStatus()).isEqualTo(PaymentStatus.PARTIALLY_REFUNDED);
		Earning e = earningOf(id);
		assertThat(e.getGross()).isEqualTo(30_000L);
		assertThat(e.getCommission()).isEqualTo(1_500L);
		assertThat(e.getNet()).isEqualTo(28_500L);
		assertThat(kinds(client)).contains(NotificationKind.CLIENT_BOOKING_REFUNDED);

		postAs(admin, "/api/admin/reservations/" + id + "/refund", "{\"amount\":30001,\"reason\":\"Too much\"}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.amount").exists());
		postAs(admin, "/api/admin/reservations/" + id + "/refund", "{\"amount\":30000,\"reason\":\"All of it\"}")
			.andExpect(status().isOk());
		assertThat(earningOf(id).getStatus()).isEqualTo(EarningStatus.REVERSED);
		assertThat(earningOf(id).getNet()).isZero();
		postAs(admin, "/api/admin/reservations/" + id + "/refund", "{\"amount\":1,\"reason\":\"Again\"}")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("BOOKING_NOT_REFUNDABLE"));
	}

	@Test
	void onlyAClosedChargedBookingCanBeRefundedAndOnlyWithThePermission() throws Exception {
		String active = confirmedWorkshop();
		postAs(admin, "/api/admin/reservations/" + active + "/refund", "{\"amount\":100,\"reason\":\"x\"}")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("BOOKING_INVALID_STATUS"));
		String id = completedWorkshop();
		postAs(user(Role.SUPPORT), "/api/admin/reservations/" + id + "/refund", "{\"amount\":100,\"reason\":\"x\"}")
			.andExpect(status().isForbidden());
		postAs(admin, "/api/admin/reservations/" + id + "/refund", "{\"amount\":0}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.amount").exists())
			.andExpect(jsonPath("$.error.details.fields.reason").exists());
	}

	// ── Payout accounts ──────────────────────────────────────────────────────

	@Test
	void theBankAccountNeedsThePasswordIsShownMaskedAndTheOwnerIsTold() throws Exception {
		getAs(artisan, "/api/artisan/payout-account").andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
		putAs(artisan, "/api/artisan/payout-account", """
				{"holderName":"F Z","bankName":"Banque","rib":"%s","currentPassword":"wrong"}""".formatted(RIB))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("AUTH_WRONG_PASSWORD"));
		putAs(artisan, "/api/artisan/payout-account", """
				{"holderName":"F Z","bankName":"Banque","rib":"12345","currentPassword":"%s"}"""
			.formatted(TestUsers.PASSWORD)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.rib").exists());
		addAccount();
		getAs(artisan, "/api/artisan/payout-account").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.rib").value("********************0170"))
			.andExpect(jsonPath("$.data.ribLast4").value("0170"))
			.andExpect(jsonPath("$.data.masked").value(true));
		assertThat(kinds(artisan)).containsExactly(NotificationKind.PAYOUT_ACCOUNT_CHANGED);
		getAs(client, "/api/artisan/payout-account").andExpect(status().isForbidden());
	}

	/** 24 digits, but not a RIB: its last two digits do not match the others (P1.11). */
	@Test
	void aMistypedRibIsRefusedAndTheSavedOneKept() throws Exception {
		addAccount();
		for (User partner : List.of(artisan, guide)) {
			String mine = "/api/" + partner.getRole().name().toLowerCase(java.util.Locale.ROOT) + "/payout-account";
			putAs(partner, mine, """
					{"holderName":"F Z","bankName":"Banque","rib":"999000000000000000000710","currentPassword":"%s"}"""
				.formatted(TestUsers.PASSWORD)).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error.code").value("PAYOUT_ACCOUNT_RIB_INVALID"));
		}
		getAs(artisan, "/api/artisan/payout-account").andExpect(jsonPath("$.data.ribLast4").value("0170"));
		getAs(guide, "/api/guide/payout-account").andExpect(jsonPath("$.data").isEmpty());
	}

	/** What a stolen copy of the database shows (P1.11): no RIB, in the account or in the payout's copy. */
	@Test
	void theDatabaseHoldsNoReadableRib() throws Exception {
		completedWorkshop();
		addAccount();
		releaseAll();
		String payoutId = createPayout();
		for (String collection : mongo.getCollectionNames()) {
			for (Document d : mongo.getCollection(collection).find()) {
				assertThat(d.toJson()).as(collection).doesNotContain(RIB).doesNotContain(RIB.substring(0, 20));
			}
		}
		getAs(superAdmin, "/api/admin/payouts/" + payoutId).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.account.rib").value(RIB))
			.andExpect(jsonPath("$.data.account.masked").value(false));
		getAs(superAdmin, "/api/admin/payouts").andExpect(jsonPath("$.data[0].account.rib").value(RIB));
	}

	/** A lost key, or an encrypted RIB copied from another partner: the payouts still show, the RIB masked. */
	@Test
	void aRibThatCannotBeReadIsShownMasked() throws Exception {
		completedWorkshop();
		addAccount();
		releaseAll();
		String payoutId = createPayout();
		mongo.updateFirst(Query.query(Criteria.where("_id").is(payoutId)),
				new org.springframework.data.mongodb.core.query.Update().set("account.ribEncrypted",
						ribs.encrypt(RIB, ProviderType.GUIDE, guideId)),
				Payout.class);
		for (String path : List.of("/api/admin/payouts/" + payoutId, "/api/admin/payouts")) {
			String account = path.endsWith("payouts") ? "$.data[0].account" : "$.data.account";
			getAs(superAdmin, path).andExpect(status().isOk())
				.andExpect(jsonPath(account + ".rib").value("********************0170"))
				.andExpect(jsonPath(account + ".masked").value(true));
		}
	}

	// ── Payouts ──────────────────────────────────────────────────────────────

	@Test
	void aPayoutTakesTheReleasedEarningsAndIsMarkedPaid() throws Exception {
		String id = completedWorkshop();
		String body = "{\"beneficiaryType\":\"ARTISAN\",\"beneficiaryId\":\"%s\"}".formatted(artisanId);
		postAs(superAdmin, "/api/admin/payouts", body).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PAYOUT_ACCOUNT_MISSING"));
		addAccount();
		postAs(superAdmin, "/api/admin/payouts", body).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PAYOUT_NOTHING_DUE"));
		releaseAll();
		getAs(admin, "/api/admin/earnings/due").andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0].beneficiaryId").value(artisanId))
			.andExpect(jsonPath("$.data[0].amount").value(38_000))
			.andExpect(jsonPath("$.data[0].hasAccount").value(true));
		postAs(admin, "/api/admin/payouts", body).andExpect(status().isForbidden());

		String payoutId = read(postAs(superAdmin, "/api/admin/payouts", body).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.amount").value(38_000))
			.andExpect(jsonPath("$.data.status").value("PENDING"))
			.andExpect(jsonPath("$.data.account.rib").value(RIB))
			.andExpect(jsonPath("$.data.reference").value(org.hamcrest.Matchers.startsWith("MS-P-"))), "$.data.id");
		assertThat(earningOf(id).getPayoutId()).isEqualTo(payoutId);
		postAs(superAdmin, "/api/admin/payouts", body).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PAYOUT_NOTHING_DUE"));
		getAs(admin, "/api/admin/payouts/" + payoutId).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.account.rib").value("********************0170"));
		getAs(user(Role.ADMIN_DATA), "/api/admin/payouts").andExpect(status().isOk())
			.andExpect(jsonPath("$.meta.total").value(1));
		getAs(artisan, "/api/artisan/earnings/summary").andExpect(jsonPath("$.data[0].inPayout").value(38_000));

		postAs(superAdmin, "/api/admin/payouts/" + payoutId + "/mark-paid", "{\"bankReference\":\"VIR-2026-001\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("PAID"));
		assertThat(earningOf(id).getStatus()).isEqualTo(EarningStatus.PAID);
		assertThat(kinds(artisan)).contains(NotificationKind.PROVIDER_PAYOUT_PAID);
		postAs(superAdmin, "/api/admin/payouts/" + payoutId + "/mark-failed", "{\"reason\":\"x\"}")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PAYOUT_INVALID_STATUS"));
		getAs(artisan, "/api/artisan/payouts").andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0].id").value(payoutId))
			.andExpect(jsonPath("$.data[0].account.rib").value("********************0170"));
		getAs(artisan, "/api/artisan/payouts/" + payoutId).andExpect(status().isOk());
		getAs(guide, "/api/guide/payouts/" + payoutId).andExpect(status().isNotFound());
		getAs(artisan, "/api/artisan/earnings/summary").andExpect(jsonPath("$.data[0].paid").value(38_000));
	}

	@Test
	void aRefundAfterThePayoutIsDeductedFromTheNextOne() throws Exception {
		String first = completedWorkshop();
		addAccount();
		releaseAll();
		String payoutId = createPayout();
		postAs(superAdmin, "/api/admin/payouts/" + payoutId + "/mark-paid", "{\"bankReference\":\"VIR-1\"}")
			.andExpect(status().isOk());

		postAs(admin, "/api/admin/reservations/" + first + "/refund", "{\"amount\":10000,\"reason\":\"Complaint\"}")
			.andExpect(status().isOk());
		List<Earning> lines = earningsOf(first);
		assertThat(lines).hasSize(2);
		Earning adjustment = lines.stream().filter(e -> e.getSource().type() == Earning.SourceType.ADJUSTMENT)
			.findFirst().orElseThrow();
		assertThat(adjustment.getNet()).isEqualTo(-9_500L);
		assertThat(adjustment.getStatus()).isEqualTo(EarningStatus.RELEASED);
		postAs(superAdmin, "/api/admin/payouts",
				"{\"beneficiaryType\":\"ARTISAN\",\"beneficiaryId\":\"%s\"}".formatted(artisanId))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PAYOUT_NOTHING_DUE"));

		String second = completedWorkshop();
		releaseAll();
		postAs(superAdmin, "/api/admin/payouts",
				"{\"beneficiaryType\":\"ARTISAN\",\"beneficiaryId\":\"%s\"}".formatted(artisanId))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.amount").value(38_000 - 9_500))
			.andExpect(jsonPath("$.data.earningIds.length()").value(2));
		assertThat(earningOf(second).getPayoutId()).isNotNull();
	}

	@Test
	void aFailedPayoutGivesItsEarningsBackToTheNextOne() throws Exception {
		String id = completedWorkshop();
		addAccount();
		releaseAll();
		String payoutId = createPayout();
		postAs(superAdmin, "/api/admin/payouts/" + payoutId + "/mark-failed", "{\"reason\":\"Account closed\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("FAILED"));
		assertThat(kinds(artisan)).contains(NotificationKind.PROVIDER_PAYOUT_PREPARED,
				NotificationKind.PROVIDER_PAYOUT_FAILED);
		assertThat(earningOf(id).getPayoutId()).isNull();
		assertThat(earningOf(id).getStatus()).isEqualTo(EarningStatus.RELEASED);
		assertThat(createPayout()).isNotEqualTo(payoutId);
	}

	@Test
	void theRunPaysEveryoneWithAnAccountAndListsTheOthers() throws Exception {
		completedWorkshop();
		addAccount();
		String tour = bookAndPay(client, "GUIDE", guideId, at("10:00"), 2, 2);
		postAs(guide, "/api/guide/reservations/" + tour + "/accept", null).andExpect(status().isOk());
		Instant end = Instant.now().minus(1, ChronoUnit.HOURS);
		shift(tour, end.minus(2, ChronoUnit.HOURS), end);
		postAs(guide, "/api/guide/reservations/" + tour + "/complete", null).andExpect(status().isOk());
		releaseAll();

		postAs(superAdmin, "/api/admin/payouts/run", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.created.length()").value(1))
			.andExpect(jsonPath("$.data.created[0].beneficiaryType").value("ARTISAN"))
			.andExpect(jsonPath("$.data.skipped.length()").value(1))
			.andExpect(jsonPath("$.data.skipped[0].beneficiaryType").value("GUIDE"))
			.andExpect(jsonPath("$.data.skipped[0].amount").value(28_500))
			.andExpect(jsonPath("$.data.skipped[0].reason").value("PAYOUT_ACCOUNT_MISSING"));
	}

	@Test
	void theFirstAndFifteenthJobPreparesThePayoutsAndTheHourlyJobReleases() throws Exception {
		String id = completedWorkshop();
		addAccount();
		mongo.updateFirst(Query.query(Criteria.where("reservationId").is(id)),
				new org.springframework.data.mongodb.core.query.Update().set("holdUntil", Instant.now().minusSeconds(1)),
				Earning.class);
		jobs.release();
		assertThat(earningOf(id).getStatus()).isEqualTo(EarningStatus.RELEASED);
		jobs.preparePayouts();
		Payout p = mongo.findAll(Payout.class).getFirst();
		assertThat(p.getAmount()).isEqualTo(38_000L);
		assertThat(p.getCreatedBy()).isNull();
		assertThat(earningOf(id).getPayoutId()).isEqualTo(p.getId());
	}

	// ── Admin payments ───────────────────────────────────────────────────────

	@Test
	void staffReadPaymentsWithoutTheClientSecret() throws Exception {
		String id = confirmedWorkshop();
		getAs(user(Role.ADMIN_DATA), "/api/admin/payments?purposeId=" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.meta.total").value(1))
			.andExpect(jsonPath("$.data[0].status").value("CAPTURED"))
			.andExpect(jsonPath("$.data[0].refundable").value(40_000))
			.andExpect(jsonPath("$.data[0].clientSecret").doesNotExist());
		getAs(admin, "/api/admin/payments/" + reservation(id).getPaymentId()).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.purposeId").value(id));
		getAs(user(Role.SUPPORT), "/api/admin/payments").andExpect(status().isForbidden());
		getAs(user(Role.SUPPORT), "/api/admin/earnings").andExpect(status().isForbidden());
	}

	@ParameterizedTest
	@CsvSource({ "payments, purposeId", "earnings, beneficiaryId", "earnings, reservationId", "earnings, orderId",
			"earnings, payoutId", "payouts, beneficiaryId" })
	void anIdFilterThatIsNotAnIdIsRefused(String list, String filter) throws Exception {
		getAs(admin, "/api/admin/" + list + "?" + filter + "=not-an-id").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.error.details.fields." + filter).value("Not a valid id"));
		// A valid id nothing has is an empty list.
		getAs(admin, "/api/admin/" + list + "?" + filter + "=" + new ObjectId()).andExpect(status().isOk())
			.andExpect(jsonPath("$.meta.total").value(0));
	}
}
