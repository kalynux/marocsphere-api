package ma.marocsphere.modules.mail.cli;

import static org.assertj.core.api.Assertions.assertThat;

import ma.marocsphere.modules.mail.mailers.FakeMailer;
import ma.marocsphere.modules.mail.mailers.OutgoingMail;
import ma.marocsphere.support.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

class MailCliTests extends ApiTest {

	@Autowired
	ApplicationContext context;

	@Autowired
	FakeMailer mailer;

	@Test
	void theTestMailLeavesInTheThreeLanguages() {
		mailer.clear();
		assertThat(MailCli.test(context, "owner@example.test")).isZero();
		assertThat(mailer.mails()).extracting(OutgoingMail::subject).containsExactly("Test des emails de MarocSphere",
				"MarocSphere email test", "اختبار البريد الإلكتروني من MarocSphere");
		assertThat(mailer.mails()).allSatisfy(m -> assertThat(m.to()).isEqualTo("owner@example.test"));
		assertThat(MailCli.test(context, "owner@example.test")).as("each run sends again").isZero();
		assertThat(mailer.mails()).hasSize(6);
	}

	@Test
	void anythingElseIsWrongUsage() {
		assertThat(MailCli.parse(new String[] { "test", "--to", "owner@example.test" })).isEqualTo("owner@example.test");
		for (String[] wrong : new String[][] { {}, { "test" }, { "test", "--to" }, { "test", "--to", "nobody" },
				{ "send", "--to", "owner@example.test" }, { "test", "--to", "owner@example.test", "more" } }) {
			assertThat(MailCli.parse(wrong)).isNull();
		}
	}
}
