package ma.marocsphere.modules.clients.dto;

import java.time.Instant;
import java.util.List;

import ma.marocsphere.core.common.Address;
import ma.marocsphere.modules.clients.models.Client;
import ma.marocsphere.modules.users.dto.AccountSummary;
import ma.marocsphere.modules.users.models.User;

/** A client as they see themselves and as the admins see them. */
public record ClientResponse(String id, AccountSummary account, List<Address> addresses, Instant createdAt) {

	public static ClientResponse of(Client client, User user) {
		return new ClientResponse(client.getId(), AccountSummary.of(user), client.getAddresses(), client.getCreatedAt());
	}
}
