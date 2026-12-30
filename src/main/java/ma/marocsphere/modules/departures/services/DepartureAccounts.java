package ma.marocsphere.modules.departures.services;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.users.events.AccountEnabledChanged;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * What a closed account does to the departures, in its own transaction (D-213): a guide's are cancelled and their
 * travellers told, a traveller's places are free again. A suspended guide's leave the site and come back with them.
 */
@Component
public class DepartureAccounts {

	private final DepartureService departures;
	private final UserService users;

	public DepartureAccounts(DepartureService departures, UserService users) {
		this.departures = departures;
		this.users = users;
	}

	@EventListener
	public void onAccountEnabledChanged(AccountEnabledChanged event) {
		if (event.enabled()
				|| users.findById(event.userId()).map(User::getStatus).orElse(null) != UserStatus.CLOSED) {
			return;
		}
		if (event.role() == Role.GUIDE) {
			departures.cancelAllOf(event.userId());
		}
		else if (event.role() == Role.CLIENT) {
			departures.forget(event.userId());
		}
	}
}
