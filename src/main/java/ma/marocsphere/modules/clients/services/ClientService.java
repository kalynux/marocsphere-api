package ma.marocsphere.modules.clients.services;

import java.util.List;
import java.util.Optional;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.clients.models.Client;
import ma.marocsphere.modules.clients.repositories.ClientRepository;
import ma.marocsphere.modules.users.services.AccountProfile;
import org.springframework.stereotype.Service;

/** Client profiles. Sign-up creates one; the client's own endpoints come in 3.2. */
@Service
public class ClientService implements AccountProfile {

	private final ClientRepository clients;

	public ClientService(ClientRepository clients) {
		this.clients = clients;
	}

	public Client createFor(String userId) {
		return clients.save(new Client(userId));
	}

	@Override
	public Role role() {
		return Role.CLIENT;
	}

	@Override
	public Optional<String> profileId(String userId) {
		return clients.findByUserId(userId).map(Client::getId);
	}

	/** Delivery addresses hold a name, a phone and a home: all removed. */
	@Override
	public void anonymise(String userId) {
		clients.findByUserId(userId).ifPresent(client -> {
			client.setAddresses(List.of());
			clients.save(client);
		});
	}
}
