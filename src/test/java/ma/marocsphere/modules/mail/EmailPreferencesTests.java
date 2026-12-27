package ma.marocsphere.modules.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.mail.dto.NewMail;
import ma.marocsphere.modules.mail.models.MailTemplate;
import ma.marocsphere.modules.mail.services.MailService;
import ma.marocsphere.modules.mail.services.StopLinks;
import ma.marocsphere.modules.users.models.EmailTopic;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import ma.marocsphere.support.ApiTest;
import ma.marocsphere.support.Mailbox;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** The switches of the mails, from the profile and from the link of a mail (launch plan P1.2, D-78). */
class EmailPreferencesTests extends ApiTest {

	static final String MINE = "/api/account/email-preferences";

	static final String STOP = "/api/public/email-preferences/stop";

	@Autowired
	MailService mails;

	@Autowired
	StopLinks links;

	@Autowired
	UserService accounts;

	boolean write(User to, MailTemplate template, String... values) {
		return mails.write(accounts.requireById(to.getId()),
				NewMail.of(template + ":" + new ObjectId(), template, "https://www.example.test", values));
	}

	ResultActions stop(String kind, String token) throws Exception {
		return postAs(null, STOP, "{\"kind\":\"%s\",\"token\":\"%s\"}".formatted(kind, token));
	}

	/** A visitor's try with a wrong token, their address given by the proxy. */
	ResultActions stopFrom(String address) throws Exception {
		return mvc.perform(withJson(post(STOP), "{\"kind\":\"REVIEWS\",\"token\":\"nobody.x\"}")
			.header("X-Forwarded-For", address));
	}

	@ParameterizedTest
	@EnumSource(value = Role.class, names = { "CLIENT", "ARTISAN", "GUIDE", "SUPPORT", "ADMIN" })
	void everyoneHasTheirTwoSwitchesOnAtTheStart(Role role) throws Exception {
		User u = user(role);
		getAs(u, MINE).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.reviews").value(true))
			.andExpect(jsonPath("$.data.messages").value(true));
		putAs(u, MINE, "{\"reviews\":true,\"messages\":false}").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.reviews").value(true))
			.andExpect(jsonPath("$.data.messages").value(false));
		getAs(u, MINE).andExpect(jsonPath("$.data.messages").value(false));
		getAs(user(role), MINE).andExpect(jsonPath("$.data.messages").value(true));
	}

	@Test
	void theyNeedASessionAndBothValues() throws Exception {
		getAs(null, MINE).andExpect(status().isUnauthorized());
		putAs(null, MINE, "{\"reviews\":true,\"messages\":false}").andExpect(status().isUnauthorized());
		putAs(user(Role.CLIENT), MINE, "{\"reviews\":true,\"messages\":\"yes\"}").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("REQUEST_MALFORMED"));
		putAs(user(Role.CLIENT), MINE, "{\"reviews\":true}").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.error.details.fields.messages").exists());
	}

	@Test
	void switchingAKindOffStopsItAndRemovesWhatHasNotLeft() throws Exception {
		User u = user(Role.ARTISAN);
		assertThat(write(u, MailTemplate.MESSAGE_RECEIVED, "Amina")).isTrue();
		assertThat(write(u, MailTemplate.REVIEW_RECEIVED, "5")).isTrue();
		putAs(u, MINE, "{\"reviews\":true,\"messages\":false}").andExpect(status().isOk());
		assertThat(Mailbox.kinds(mongo, u)).containsExactly(MailTemplate.REVIEW_RECEIVED);
		assertThat(write(u, MailTemplate.MESSAGE_RECEIVED, "Amina")).isFalse();
		assertThat(write(u, MailTemplate.SUPPORT_CLOSED)).isFalse();
		assertThat(write(u, MailTemplate.LISTING_SHOWN, "Tajine")).as("always sent").isTrue();

		putAs(u, MINE, "{\"reviews\":true,\"messages\":true}").andExpect(status().isOk());
		assertThat(write(u, MailTemplate.MESSAGE_RECEIVED, "Amina")).isTrue();
	}

	@Test
	void theLinkOfAMailStopsItsKindWithoutSigningIn() throws Exception {
		User u = user(Role.GUIDE);
		write(u, MailTemplate.REVIEW_RECEIVED, "5");
		String token = links.token(u.getId(), EmailTopic.REVIEWS);
		assertThat(Mailbox.of(mongo, u).getFirst().getText())
			.contains("https://www.example.test/stop-emails?kind=REVIEWS&token=" + token);
		for (int click = 0; click < 2; click++) {
			stop("REVIEWS", token).andExpect(status().isOk()).andExpect(jsonPath("$.data.kind").value("REVIEWS"));
		}
		assertThat(Mailbox.of(mongo, u)).isEmpty();
		getAs(u, MINE).andExpect(jsonPath("$.data.reviews").value(false))
			.andExpect(jsonPath("$.data.messages").value(true));
	}

	@Test
	void aTokenIsForOnePersonAndOneKind() throws Exception {
		User u = user(Role.GUIDE);
		User other = user(Role.GUIDE);
		String token = links.token(u.getId(), EmailTopic.REVIEWS);
		String signature = token.substring(token.indexOf('.'));
		for (String forged : new String[] { other.getId() + signature, u.getId() + ".", u.getId(), signature,
				token + "x", links.token(new ObjectId().toHexString(), EmailTopic.REVIEWS) }) {
			stop("REVIEWS", forged).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error.code").value("EMAIL_STOP_LINK_INVALID"));
		}
		stop("MESSAGES", token).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("EMAIL_STOP_LINK_INVALID"));
		getAs(u, MINE).andExpect(jsonPath("$.data.reviews").value(true)).andExpect(jsonPath("$.data.messages").value(true));
		getAs(other, MINE).andExpect(jsonPath("$.data.reviews").value(true));
	}

	@Test
	void aTokenIsNotASession() throws Exception {
		User u = user(Role.CLIENT);
		String token = links.token(u.getId(), EmailTopic.MESSAGES);
		call(get(MINE), "Bearer " + token)
			.andExpect(status().isUnauthorized());
	}

	@Test
	void theLinkOfAClosedAccountIsRefused() throws Exception {
		User u = user(Role.CLIENT);
		String token = links.token(u.getId(), EmailTopic.MESSAGES);
		accounts.closeAndAnonymise(u.getId());
		stop("MESSAGES", token).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("EMAIL_STOP_LINK_INVALID"));
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = { "{\"kind\":\"ORDERS\",\"token\":\"x\"}|REQUEST_MALFORMED",
			"{\"kind\":\"\",\"token\":\"x\"}|REQUEST_MALFORMED", "{\"token\":\"x\"}|VALIDATION_ERROR",
			"{\"kind\":\"REVIEWS\"}|VALIDATION_ERROR", "{\"kind\":\"REVIEWS\",\"token\":\" \"}|VALIDATION_ERROR" })
	void aWrongBodyIsRefused(String body, String code) throws Exception {
		postAs(null, STOP, body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value(code));
	}

	@Test
	void theOpenRouteIsLimitedPerAddress() throws Exception {
		for (int i = 0; i < 30; i++) {
			stopFrom("203.0.113.7").andExpect(status().isBadRequest());
		}
		stopFrom("198.51.100.9").andExpect(status().isBadRequest());
		stopFrom("203.0.113.7").andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.error.code").value("RATE_LIMITED"));
	}
}
