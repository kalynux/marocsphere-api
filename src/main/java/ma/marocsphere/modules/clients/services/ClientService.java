package ma.marocsphere.modules.clients.services;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.Address;
import ma.marocsphere.core.common.AddressRequest;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.clients.dto.ClientResponse;
import ma.marocsphere.modules.clients.models.Client;
import ma.marocsphere.modules.clients.repositories.ClientRepository;
import ma.marocsphere.modules.users.dto.AccountFields;
import ma.marocsphere.modules.users.dto.NewAccountFields;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.AccountProfile;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * Client profiles: the client's own view and delivery addresses (ADR-002 D-5), and the admin
 * list, create, edit, suspend and close (inventory #33–#40).
 */
@Service
public class ClientService implements AccountProfile {

	/** ADR-002 D-5. */
	public static final int MAX_ADDRESSES = 10;

	private final ClientRepository clients;
	private final UserService users;
	private final MongoTemplate mongo;

	public ClientService(ClientRepository clients, UserService users, MongoTemplate mongo) {
		this.clients = clients;
		this.users = users;
		this.mongo = mongo;
	}

	// ── AccountProfile ───────────────────────────────────────────────────────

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
			saveAddresses(client, List.of());
		});
	}

	// ── The client's own ─────────────────────────────────────────────────────

	public Client requireOwn(String userId) {
		return clients.findByUserId(userId)
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Client profile not found"));
	}

	public ClientResponse view(Client client) {
		return ClientResponse.of(client, users.requireAccountOf(client.getUserId()));
	}

	/** The first address becomes the default; one marked default takes over from the old one. */
	public Address addAddress(String userId, AddressRequest req) {
		Client client = requireOwn(userId);
		List<Address> list = new ArrayList<>(client.getAddresses());
		if (list.size() >= MAX_ADDRESSES) {
			throw new AppException(ErrorCode.CLIENT_ADDRESS_LIMIT_REACHED);
		}
		boolean makeDefault = list.isEmpty() || Boolean.TRUE.equals(req.isDefault());
		Address added = req.toAddress(new ObjectId().toHexString(), makeDefault);
		if (makeDefault) {
			list = withoutDefault(list);
		}
		list.add(added);
		saveAddresses(client, list);
		return added;
	}

	/**
	 * Replaces an address. {@code isDefault}: true makes it the default, false hands the default to
	 * another address (if there is one), absent keeps it as it is. There is always exactly one
	 * default while the list is not empty.
	 */
	public Address updateAddress(String userId, String addressId, AddressRequest req) {
		Client client = requireOwn(userId);
		List<Address> list = new ArrayList<>(client.getAddresses());
		int index = indexOf(list, addressId);
		boolean wasDefault = Boolean.TRUE.equals(list.get(index).isDefault());
		boolean isDefault = req.isDefault() == null ? wasDefault : req.isDefault();
		if (!isDefault && wasDefault && list.size() == 1) {
			isDefault = true;
		}
		if (isDefault) {
			list = withoutDefault(list);
		}
		Address updated = req.toAddress(addressId, isDefault);
		list.set(index, updated);
		if (!isDefault && wasDefault) {
			int other = index == 0 ? 1 : 0;
			list.set(other, withDefault(list.get(other), true));
		}
		saveAddresses(client, list);
		return updated;
	}

	public void deleteAddress(String userId, String addressId) {
		Client client = requireOwn(userId);
		List<Address> list = new ArrayList<>(client.getAddresses());
		int index = indexOf(list, addressId);
		Address removed = list.remove(index);
		if (Boolean.TRUE.equals(removed.isDefault()) && !list.isEmpty()) {
			list.set(0, withDefault(list.get(0), true));
		}
		saveAddresses(client, list);
	}

	// ── Kept by reviews (P2.7) ───────────────────────────────────────────────

	/**
	 * The client does not review MarocSphere now. Only this field is written, so an address saved at
	 * the same moment is kept. Does nothing for an account without a client profile.
	 */
	public void putOffPlatformReview(String userId, Instant now) {
		mongo.updateFirst(Query.query(Criteria.where("userId").is(userId)),
				Update.update("platformReviewLaterAt", now), Client.class);
	}

	// ── Admin ────────────────────────────────────────────────────────────────

	public Client require(String clientId) {
		return (clientId == null || !ObjectId.isValid(clientId) ? Optional.<Client>empty() : clients.findById(clientId))
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Client not found"));
	}

	public Page<ClientResponse> adminPage(UserStatus status, String q, Pageable pageable) {
		Page<User> accounts = users.page(Role.CLIENT, status, q, pageable);
		Map<String, Client> byUser = clients.findByUserIdIn(accounts.map(User::getId).getContent())
			.stream()
			.collect(Collectors.toMap(Client::getUserId, Function.identity()));
		return accounts.map(u -> byUser.containsKey(u.getId()) ? ClientResponse.of(byUser.get(u.getId()), u) : null);
	}

	public ClientResponse adminCreate(NewAccountFields account) {
		User user = users.newUserByAdmin(account, Role.CLIENT);
		Client[] created = new Client[1];
		users.insertWithProfile(user, () -> created[0] = createFor(user.getId()));
		return ClientResponse.of(created[0], user);
	}

	public ClientResponse adminUpdate(String clientId, AccountFields account) {
		Client client = require(clientId);
		return ClientResponse.of(client, users.updateIdentity(client.getUserId(), account));
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	/** Only the addresses are written: a save of the whole profile would undo what changed meanwhile. */
	private void saveAddresses(Client client, List<Address> list) {
		client.setAddresses(list);
		mongo.updateFirst(Query.query(Criteria.where("_id").is(client.getId())),
				Update.update("addresses", list).currentDate("updatedAt"), Client.class);
	}

	private static int indexOf(List<Address> list, String addressId) {
		for (int i = 0; i < list.size(); i++) {
			if (list.get(i).id() != null && list.get(i).id().equals(addressId)) {
				return i;
			}
		}
		throw new AppException(ErrorCode.NOT_FOUND, "Address not found");
	}

	private static List<Address> withoutDefault(List<Address> list) {
		return new ArrayList<>(list.stream().map(a -> withDefault(a, false)).toList());
	}

	private static Address withDefault(Address a, boolean isDefault) {
		return new Address(a.id(), a.fullName(), a.phone(), a.line1(), a.line2(), a.city(), a.postalCode(),
				a.countryCode(), isDefault);
	}
}
