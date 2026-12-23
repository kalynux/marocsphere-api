package ma.marocsphere.modules.dmcs.services;

import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.dmcs.dto.DmcDtos;
import ma.marocsphere.modules.dmcs.dto.DmcDtos.DmcResponse;
import ma.marocsphere.modules.dmcs.models.Dmc;
import ma.marocsphere.modules.dmcs.repositories.DmcRepository;
import ma.marocsphere.modules.users.dto.AccountFields;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.AccountProfile;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

/** DMCs: admin CRUD only (D-18). The company is not personal data: closing keeps its name. */
@Service
public class DmcService implements AccountProfile {

	private final DmcRepository dmcs;
	private final UserService users;

	public DmcService(DmcRepository dmcs, UserService users) {
		this.dmcs = dmcs;
		this.users = users;
	}

	@Override
	public Role role() {
		return Role.DMC;
	}

	@Override
	public Optional<String> profileId(String userId) {
		return dmcs.findByUserId(userId).map(Dmc::getId);
	}

	@Override
	public void anonymise(String userId) {
		// The contact person lives on `users`, already anonymised; the company name stays.
	}

	public DmcResponse view(Dmc dmc) {
		return DmcResponse.of(dmc, users.requireAccountOf(dmc.getUserId()));
	}

	public Dmc require(String id) {
		return findById(id).orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "DMC not found"));
	}

	public Optional<Dmc> findById(String id) {
		return id == null || !ObjectId.isValid(id) ? Optional.empty() : dmcs.findById(id);
	}

	/**
	 * The DMC an artisan or guide is linked to, as an admin form gives it: blank = none.
	 *
	 * @throws AppException VALIDATION_ERROR on {@code dmcId} when there is no such DMC
	 */
	public String resolve(String dmcId) {
		if (dmcId == null || dmcId.isBlank()) {
			return null;
		}
		return findById(dmcId.trim()).map(Dmc::getId)
			.orElseThrow(() -> UserService.invalidField("dmcId", "No DMC with this id"));
	}

	public Page<DmcResponse> adminPage(UserStatus status, String q, Pageable pageable) {
		Page<User> accounts = users.page(Role.DMC, status, q, pageable);
		Map<String, Dmc> byUser = dmcs.findByUserIdIn(accounts.map(User::getId).getContent())
			.stream()
			.collect(Collectors.toMap(Dmc::getUserId, Function.identity()));
		return accounts.map(u -> byUser.containsKey(u.getId()) ? DmcResponse.of(byUser.get(u.getId()), u) : null);
	}

	public DmcResponse create(DmcDtos.Create req) {
		User user = users.newUserByAdmin(req.account(), Role.DMC);
		Dmc[] created = new Dmc[1];
		users.insertWithProfile(user,
				() -> created[0] = dmcs.save(new Dmc(user.getId(), req.profile().companyName().trim(),
						blankToNull(req.profile().coverageArea()))));
		return DmcResponse.of(created[0], user);
	}

	public DmcResponse update(String id, AccountFields account, DmcDtos.Profile profile) {
		Dmc dmc = require(id);
		User user = users.updateIdentity(dmc.getUserId(), account);
		dmc.setCompanyName(profile.companyName().trim());
		dmc.setCoverageArea(blankToNull(profile.coverageArea()));
		return DmcResponse.of(dmcs.save(dmc), user);
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}
}
