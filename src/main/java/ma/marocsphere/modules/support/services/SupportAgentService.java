package ma.marocsphere.modules.support.services;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.support.dto.SupportAgentDtos;
import ma.marocsphere.modules.support.dto.SupportAgentDtos.SupportAgentResponse;
import ma.marocsphere.modules.support.models.SupportAgent;
import ma.marocsphere.modules.support.repositories.SupportAgentRepository;
import ma.marocsphere.modules.users.dto.AccountFields;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.AccountProfile;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

/** Support agents (3.7): admins create and manage them; they answer the support conversations. */
@Service
public class SupportAgentService implements AccountProfile {

	private final SupportAgentRepository agents;
	private final UserService users;

	public SupportAgentService(SupportAgentRepository agents, UserService users) {
		this.agents = agents;
		this.users = users;
	}

	@Override
	public Role role() {
		return Role.SUPPORT;
	}

	@Override
	public Optional<String> profileId(String userId) {
		return agents.findByUserId(userId).map(SupportAgent::getId);
	}

	@Override
	public void anonymise(String userId) {
		// Specialty and area are not personal; the name lives on `users`, already anonymised.
	}

	/** The signed-in agent's profile. */
	public SupportAgent requireOwn(String userId) {
		return agents.findByUserId(userId)
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Support agent profile not found"));
	}

	public SupportAgent require(String id) {
		return (id == null || !ObjectId.isValid(id) ? Optional.<SupportAgent>empty() : agents.findById(id))
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Support agent not found"));
	}

	public Map<String, SupportAgent> findByIds(Collection<String> ids) {
		List<String> valid = ids.stream().filter(id -> id != null && ObjectId.isValid(id)).distinct().toList();
		return agents.findAllById(valid).stream().collect(Collectors.toMap(SupportAgent::getId, Function.identity()));
	}

	public Page<SupportAgentResponse> adminPage(UserStatus status, String q, Pageable pageable) {
		Page<User> accounts = users.page(Role.SUPPORT, status, q, pageable);
		Map<String, SupportAgent> byUser = agents.findByUserIdIn(accounts.map(User::getId).getContent())
			.stream()
			.collect(Collectors.toMap(SupportAgent::getUserId, Function.identity()));
		return accounts.map(u -> byUser.containsKey(u.getId()) ? SupportAgentResponse.of(byUser.get(u.getId()), u) : null);
	}

	public SupportAgentResponse view(SupportAgent agent) {
		return SupportAgentResponse.of(agent, users.requireById(agent.getUserId()));
	}

	public SupportAgentResponse create(SupportAgentDtos.Create req) {
		User user = users.newUserByAdmin(req.account(), Role.SUPPORT);
		SupportAgent[] created = new SupportAgent[1];
		SupportAgentDtos.Profile profile = req.profile();
		users.insertWithProfile(user, () -> created[0] = agents.save(new SupportAgent(user.getId(),
				profile == null ? null : blankToNull(profile.specialty()),
				profile == null ? null : blankToNull(profile.coverageArea()))));
		return SupportAgentResponse.of(created[0], user);
	}

	public SupportAgentResponse update(String id, AccountFields account, SupportAgentDtos.Profile profile) {
		SupportAgent agent = require(id);
		User user = users.updateIdentity(agent.getUserId(), account);
		agent.setSpecialty(profile == null ? null : blankToNull(profile.specialty()));
		agent.setCoverageArea(profile == null ? null : blankToNull(profile.coverageArea()));
		return SupportAgentResponse.of(agents.save(agent), user);
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}
}
