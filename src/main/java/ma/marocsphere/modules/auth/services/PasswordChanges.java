package ma.marocsphere.modules.auth.services;

import java.time.Instant;

import ma.marocsphere.config.AppLinksProperties;
import ma.marocsphere.modules.auth.models.PasswordReset;
import ma.marocsphere.modules.mail.dto.NewMail;
import ma.marocsphere.modules.mail.models.MailTemplate;
import ma.marocsphere.modules.mail.services.MailService;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * What always goes with a new password, from the profile or from a reset link (D-83): the sessions end,
 * a reset link or a change of address still waiting is cancelled (D-86), and the account's owner is told by a mail
 * nobody can switch off.
 */
@Component
class PasswordChanges {

	private final UserService users;
	private final MailService mails;
	private final MongoTemplate mongo;
	private final AppLinksProperties links;
	private final EmailChangeService emailChanges;

	PasswordChanges(UserService users, MailService mails, MongoTemplate mongo, AppLinksProperties links,
			EmailChangeService emailChanges) {
		this.users = users;
		this.mails = mails;
		this.mongo = mongo;
		this.links = links;
		this.emailChanges = emailChanges;
	}

	/**
	 * Call it in a transaction, with the user read in that same transaction.
	 *
	 * @return when the change counts from ({@link UserService#setPassword})
	 */
	Instant replace(User user, String newPassword) {
		Instant changedAt = users.setPassword(user, newPassword);
		mongo.remove(Query.query(Criteria.where("_id").is(user.getId())), PasswordReset.class);
		emailChanges.remove(user.getId());
		// Each change is an event of its own, so its key holds the time.
		mails.write(user, NewMail.of("password-changed:" + user.getId() + ":" + changedAt.getEpochSecond(),
				MailTemplate.PASSWORD_CHANGED, links.signInOf(user.getRole())));
		return changedAt;
	}
}
