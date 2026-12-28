package ma.marocsphere.modules.notifications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import ma.marocsphere.modules.mail.models.MailTemplate;
import ma.marocsphere.modules.mail.models.OutboxMail;
import ma.marocsphere.modules.notifications.models.NotificationKind;
import ma.marocsphere.modules.orders.OrderApiTest;
import ma.marocsphere.modules.orders.models.Order;
import ma.marocsphere.modules.reviews.services.ReviewInvitations;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.Mailbox;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

/** The reminder to ship an order and the invitation to review after a delivery (launch plan P2.6, D-90). */
class OrderReminderTests extends OrderApiTest {

	static final Duration SECOND = Duration.ofSeconds(1);

	@Autowired
	ReviewInvitations invitations;

	List<OutboxMail> mails(User who, MailTemplate template) {
		return Mailbox.of(mongo, who).stream().filter(m -> m.getTemplate() == template).toList();
	}

	@Test
	void eachArtisanIsRemindedOnceADayBeforeTheOrderIsCancelled() throws Exception {
		Order o = potterOrder(paidOrders());
		Instant due = o.getShipBy().minus(Duration.ofHours(24));

		assertThat(orders.remindToShip(due.minus(SECOND))).isZero();
		assertThat(orders.remindToShip(o.getShipBy().minus(Duration.ofHours(23)))).as("the potter and the tanner")
			.isEqualTo(2);
		assertThat(orders.remindToShip(o.getShipBy().minus(Duration.ofHours(1)))).as("once").isZero();

		assertThat(kinds(potter)).containsOnlyOnce(NotificationKind.PROVIDER_ORDER_REMINDER);
		assertThat(kinds(tanner)).containsOnlyOnce(NotificationKind.PROVIDER_ORDER_REMINDER);
		List<OutboxMail> mails = mails(potter, MailTemplate.ORDER_SHIP_REMINDER);
		assertThat(mails).hasSize(1);
		assertThat(mails.getFirst().getText()).contains(o.getReference(), "2 × Tajine");
		assertThat(mails.getFirst().getHtml()).contains("href=\"https://partner.example.test/orders/" + o.getId() + "\"");
		assertThat(mails.getFirst().getExpiresAt()).isEqualTo(o.getShipBy());
	}

	@Test
	void anArtisanWithLittleTimeIsRemindedHalfWay() throws Exception {
		Order o = potterOrder(paidOrders());
		Instant paid = Instant.parse("2027-03-01T08:00:00Z");
		mongo.updateFirst(Query.query(Criteria.where("_id").is(o.getId())),
				new Update().set("paidAt", paid).set("shipBy", paid.plus(Duration.ofHours(24))), Order.class);
		assertThat(orders.remindToShip(paid.plus(Duration.ofHours(12)).minus(SECOND))).isZero();
		assertThat(orders.remindToShip(paid.plus(Duration.ofHours(12)))).isEqualTo(1);
	}

	@Test
	void anOrderAlreadyShippedIsNotRemindedOf() throws Exception {
		Order o = potterOrder(paidOrders());
		ship(o);
		assertThat(orders.remindToShip(o.getShipBy().minus(Duration.ofHours(1)))).as("only the tanner's").isEqualTo(1);
		assertThat(kinds(potter)).doesNotContain(NotificationKind.PROVIDER_ORDER_REMINDER);
	}

	@Test
	void aReminderThatHasNotLeftIsWithdrawnByTheShipping() throws Exception {
		Order o = potterOrder(paidOrders());
		orders.remindToShip(o.getShipBy().minus(Duration.ofHours(1)));
		assertThat(mails(potter, MailTemplate.ORDER_SHIP_REMINDER)).hasSize(1);
		ship(o);
		assertThat(mails(potter, MailTemplate.ORDER_SHIP_REMINDER)).isEmpty();
	}

	@Test
	void aCancelledOrderIsNotRemindedOfAndItsReminderIsWithdrawn() throws Exception {
		Order o = potterOrder(paidOrders());
		orders.remindToShip(o.getShipBy().minus(Duration.ofHours(1)));
		assertThat(mails(potter, MailTemplate.ORDER_SHIP_REMINDER)).hasSize(1);
		postAs(client, CLIENT_ORDERS + "/" + o.getId() + "/cancel", null).andExpect(status().isOk());
		assertThat(mails(potter, MailTemplate.ORDER_SHIP_REMINDER)).isEmpty();

		Order second = potterOrder(paidOrders());
		postAs(client, CLIENT_ORDERS + "/" + second.getId() + "/cancel", null).andExpect(status().isOk());
		orders.remindToShip(second.getShipBy().minus(Duration.ofHours(1)));
		assertThat(mails(potter, MailTemplate.ORDER_SHIP_REMINDER)).isEmpty();
	}

	@Test
	void theClientIsInvitedToReviewADayAfterTheDelivery() throws Exception {
		Order o = deliver(ship(potterOrder(paidOrders())));
		Instant due = o.getDeliveredAt().plus(Duration.ofDays(1));
		assertThat(invitations.send(due.minus(SECOND))).isZero();
		assertThat(invitations.send(due)).as("the tanner has not shipped").isEqualTo(1);
		assertThat(invitations.send(due.plus(Duration.ofHours(1)))).isZero();
		List<OutboxMail> mails = mails(client, MailTemplate.REVIEW_INVITATION);
		assertThat(mails).hasSize(1);
		assertThat(mails.getFirst().getText()).contains(o.getReference());
		assertThat(mails.getFirst().getHtml()).contains("href=\"https://www.example.test/account/orders/" + o.getId() + "\"");
	}
}
