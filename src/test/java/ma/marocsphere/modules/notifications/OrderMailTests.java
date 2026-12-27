package ma.marocsphere.modules.notifications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.modules.mail.models.MailTemplate;
import ma.marocsphere.modules.mail.models.OutboxMail;
import ma.marocsphere.modules.orders.OrderApiTest;
import ma.marocsphere.modules.orders.events.OrderEvents;
import ma.marocsphere.modules.orders.models.Order;
import ma.marocsphere.modules.orders.models.OrderStatus;
import ma.marocsphere.modules.payments.providers.PaymentProvider;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.Mailbox;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** The mails of an order (launch plan P1.2, D-78). */
class OrderMailTests extends OrderApiTest {

	@MockitoSpyBean
	PaymentProvider provider;

	@Autowired
	ApplicationEventPublisher events;

	@Autowired
	Transactions transactions;

	List<MailTemplate> mails(User who) {
		return Mailbox.kinds(mongo, who);
	}

	OutboxMail only(User who) {
		List<OutboxMail> mails = Mailbox.of(mongo, who);
		assertThat(mails).hasSize(1);
		assertThat(mails.getFirst().getNextAttemptAt()).as("it may leave").isBeforeOrEqualTo(Instant.now());
		return mails.getFirst();
	}

	@Test
	void aPaymentForTwoArtisansIsOneMailToTheClientAndOneToEachArtisan() throws Exception {
		List<Order> paid = paidOrders();
		OutboxMail summary = only(client);
		assertThat(summary.getTemplate()).isEqualTo(MailTemplate.ORDERS_PAID);
		assertThat(summary.getText())
			.contains(paid.getFirst().getReference(), paid.getLast().getReference())
			.contains("2 × Tajine: 700.00\u00a0MAD", "1 × Bag: 1,200.00\u00a0MAD")
			.contains("Shipping: 45.00\u00a0MAD", "Total paid: 1,980.00\u00a0MAD");
		assertThat(summary.getHtml()).contains("href=\"https://www.example.test/account/orders\"");

		Order tajineOrder = potterOrder(paid);
		assertThat(only(potter).getTemplate()).isEqualTo(MailTemplate.ORDER_TO_SHIP);
		assertThat(only(potter).getText()).contains("2 × Tajine", tajineOrder.getReference()).doesNotContain("Bag");
		assertThat(only(potter).getHtml())
			.contains("href=\"https://partner.example.test/orders/" + tajineOrder.getId() + "\"");
		assertThat(only(tanner).getText()).contains("1 × Bag").doesNotContain("Tajine");
	}

	@Test
	void oneOrderLinksToItsPage() throws Exception {
		add(client, bag, 1);
		Checkout c = checkout(client, quote(client, home));
		assertThat(mails(client)).as("nothing before the payment").isEmpty();
		pay(c.secret(), "SUCCEEDED");
		String id = orders.byCheckout(c.id()).getFirst().getId();
		assertThat(only(client).getHtml()).contains("href=\"https://www.example.test/account/orders/" + id + "\"");
	}

	@Test
	void shippingThenDeliveryTellTheClient() throws Exception {
		Order o = potterOrder(paidOrders());
		Mailbox.empty(mongo);
		Order shipped = ship(o);
		assertThat(only(client).getTemplate()).isEqualTo(MailTemplate.ORDER_SHIPPED);
		assertThat(only(client).getText()).contains(shipped.getTrackingNumber(), o.getReference());

		assertThat(deliver(o).getStatus()).isEqualTo(OrderStatus.DELIVERED);
		shipments.refreshMoving();
		assertThat(mails(client)).containsExactly(MailTemplate.ORDER_SHIPPED, MailTemplate.ORDER_DELIVERED);
		assertThat(mails(potter)).isEmpty();
	}

	@Test
	void aDeliveryProblemTellsTheClientAndAReturnedParcelTellsBoth() throws Exception {
		List<Order> paid = paidOrders();
		Order problem = potterOrder(paid);
		ship(problem);
		Mailbox.empty(mongo);
		age(problem, Duration.ofHours(3), 'E');
		shipments.refreshMoving();
		assertThat(orders.require(problem.getId()).getStatus()).isEqualTo(OrderStatus.DELIVERY_FAILED);
		assertThat(mails(client)).containsExactly(MailTemplate.ORDER_DELIVERY_PROBLEM);
		assertThat(mails(potter)).isEmpty();

		add(client, tajine, 1);
		Checkout c = checkout(client, quote(client, home));
		pay(c.secret(), "SUCCEEDED");
		Order returned = orders.byCheckout(c.id()).getFirst();
		ship(returned);
		Mailbox.empty(mongo);
		age(returned, Duration.ofHours(3), 'R');
		shipments.refreshMoving();
		assertThat(orders.require(returned.getId()).getStatus()).isEqualTo(OrderStatus.RETURNED);
		assertThat(mails(client)).containsExactly(MailTemplate.ORDER_RETURNED);
		assertThat(mails(potter)).containsExactly(MailTemplate.ORDER_RETURNED_ARTISAN);
	}

	@Test
	void aCancellationTellsTheOtherSideAndTheClientWhatComesBack() throws Exception {
		List<Order> paid = paidOrders();
		Mailbox.empty(mongo);
		Order o = potterOrder(paid);
		postAs(potter, ARTISAN_ORDERS + "/" + o.getId() + "/cancel", "{\"reason\":\"Broken in the kiln\"}")
			.andExpect(status().isOk());
		OutboxMail mail = only(client);
		assertThat(mail.getTemplate()).isEqualTo(MailTemplate.ORDER_CANCELLED);
		assertThat(mail.getText()).contains("by the artisan", "Broken in the kiln", "refunded 745.00\u00a0MAD");
		assertThat(mails(potter)).isEmpty();

		Mailbox.empty(mongo);
		Order other = paid.stream().filter(p -> !p.getId().equals(o.getId())).findFirst().orElseThrow();
		postAs(client, CLIENT_ORDERS + "/" + other.getId() + "/cancel", null).andExpect(status().isOk());
		assertThat(only(client).getTemplate()).isEqualTo(MailTemplate.ORDER_CANCELLED);
		assertThat(only(client).getText()).contains("at your request", "refunded 1,235.00\u00a0MAD")
			.doesNotContain("Reason given");
		assertThat(only(tanner).getTemplate()).isEqualTo(MailTemplate.ORDER_CANCELLED_ARTISAN);
		assertThat(only(tanner).getText()).contains("by the client", "Do not ship it").doesNotContain("Reason given");
	}

	@Test
	void aRefundThatIsRefusedLeavesTheOrderAndSendsNothing() throws Exception {
		Order o = potterOrder(paidOrders());
		Mailbox.empty(mongo);
		doThrow(new IllegalStateException("the processor is away")).when(provider).refund(any(), anyLong(), any());
		postAs(potter, ARTISAN_ORDERS + "/" + o.getId() + "/cancel", "{\"reason\":\"Broken\"}")
			.andExpect(status().is5xxServerError());
		assertThat(orders.require(o.getId()).getStatus()).isEqualTo(OrderStatus.TO_SHIP);
		assertThat(mails(client)).isEmpty();
	}

	@Test
	void staffCancellingWithoutARefundSaySo() throws Exception {
		Order o = potterOrder(paidOrders());
		Mailbox.empty(mongo);
		postAs(user(Role.ADMIN), "/api/admin/orders/" + o.getId() + "/cancel",
				"{\"reason\":\"Agreed by phone\",\"refundAmount\":0}")
			.andExpect(status().isOk());
		assertThat(only(client).getText()).contains("by MarocSphere", "Agreed by phone", "without a refund")
			.doesNotContain("0.00");
	}

	@Test
	void theEventsOfAnOrderToldTwiceAreOneMailEach() throws Exception {
		Order o = potterOrder(paidOrders());
		tellAgain(new OrderEvents.Moved(o, OrderStatus.AWAITING_PAYMENT));
		assertThat(mails(client)).containsExactly(MailTemplate.ORDERS_PAID);
		assertThat(mails(potter)).containsExactly(MailTemplate.ORDER_TO_SHIP);
		tellAgain(new OrderEvents.Moved(ship(o), OrderStatus.TO_SHIP));
		assertThat(mails(client)).containsExactly(MailTemplate.ORDERS_PAID, MailTemplate.ORDER_SHIPPED);
		for (long total : new long[] { 5_000, 5_000, 7_000 }) {
			tellAgain(new OrderEvents.Refunded(o, 1_000, total, false, false));
		}
		assertThat(mails(client)).as("one per total refunded").containsExactly(MailTemplate.ORDERS_PAID,
				MailTemplate.ORDER_SHIPPED, MailTemplate.ORDER_REFUNDED, MailTemplate.ORDER_REFUNDED);
	}

	void tellAgain(Object event) {
		transactions.write(() -> {
			events.publishEvent(event);
			return null;
		});
	}

	@Test
	void anOrderNotShippedInTimeTellsBothWithoutInventingAReason() throws Exception {
		Order o = potterOrder(paidOrders());
		Mailbox.empty(mongo);
		assertThat(orders.cancelUnshipped(o.getShipBy().plusSeconds(60))).isEqualTo(2);
		List<OutboxMail> toClient = Mailbox.of(mongo, client);
		assertThat(toClient).extracting(OutboxMail::getTemplate)
			.containsExactly(MailTemplate.ORDER_CANCELLED, MailTemplate.ORDER_CANCELLED);
		assertThat(toClient).allSatisfy(m -> assertThat(m.getText()).contains("not shipped in time", "refunded")
			.doesNotContain("Reason given"));
		assertThat(only(potter).getTemplate()).isEqualTo(MailTemplate.ORDER_CANCELLED_ARTISAN);
	}

	@Test
	void eachRefundByStaffHasItsMail() throws Exception {
		Order o = potterOrder(paidOrders());
		ship(o);
		deliver(o);
		Mailbox.empty(mongo);
		User admin = user(Role.ADMIN);
		for (String amount : List.of("5000", "2000")) {
			postAs(admin, "/api/admin/orders/" + o.getId() + "/refund", "{\"amount\":" + amount + ",\"reason\":\"Crack\"}")
				.andExpect(status().isOk());
		}
		List<OutboxMail> mails = Mailbox.of(mongo, client);
		assertThat(mails).extracting(OutboxMail::getTemplate)
			.containsExactly(MailTemplate.ORDER_REFUNDED, MailTemplate.ORDER_REFUNDED);
		assertThat(mails.getFirst().getText()).contains("50.00\u00a0MAD");
		assertThat(mails.getLast().getText()).contains("20.00\u00a0MAD");
	}
}
