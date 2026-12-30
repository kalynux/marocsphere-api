package ma.marocsphere.modules.trips.services;

import java.time.Clock;
import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.trips.models.TripGroup;
import ma.marocsphere.modules.trips.models.TripMember;
import ma.marocsphere.modules.trips.models.TripMemberStatus;
import ma.marocsphere.modules.trips.models.TripMessage;
import ma.marocsphere.modules.trips.models.TripProposal;
import ma.marocsphere.modules.trips.models.TripStatus;
import ma.marocsphere.modules.users.events.AccountEnabledChanged;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.context.event.EventListener;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * What an account's end does to the travel groups, in the account's own transaction (D-212): those a suspended person
 * organises leave the site and come back with them; a closed one leaves every group, with their messages, their
 * proposals and their votes (D-38), and the groups they organised are closed, for the others to read.
 */
@Component
public class TripAccounts {

	private final MongoTemplate mongo;
	private final UserService users;
	private final Clock clock;

	public TripAccounts(MongoTemplate mongo, UserService users, Clock clock) {
		this.mongo = mongo;
		this.users = users;
		this.clock = clock;
	}

	@EventListener
	public void onAccountEnabledChanged(AccountEnabledChanged event) {
		if (event.role() != Role.CLIENT) {
			return;
		}
		String userId = event.userId();
		mongo.updateMulti(where("organiserUserId", userId), change().set("organiserEnabled", event.enabled()),
				TripGroup.class);
		if (event.enabled() || users.findById(userId).map(User::getStatus).orElse(null) != UserStatus.CLOSED) {
			return;
		}
		mongo.updateMulti(where("organiserUserId", userId),
				change().set("status", TripStatus.CLOSED).unset("description"), TripGroup.class);
		List<String> left = mongo.findAllAndRemove(where("userId", userId), TripMember.class)
			.stream()
			.filter(m -> m.getStatus() == TripMemberStatus.MEMBER)
			.map(TripMember::getTripId)
			.toList();
		mongo.updateMulti(Query.query(Criteria.where("_id").in(left)), change().inc("memberCount", -1), TripGroup.class);
		mongo.remove(where("senderUserId", userId), TripMessage.class);
		mongo.remove(where("userId", userId), TripProposal.class);
		mongo.updateMulti(where("voterUserIds", userId), new Update().pull("voterUserIds", userId), TripProposal.class);
	}

	private Update change() {
		return new Update().set("updatedAt", clock.instant()).inc("version", 1);
	}

	private static Query where(String field, String userId) {
		return Query.query(Criteria.where(field).is(userId));
	}
}
