package ma.marocsphere.modules.auth.services;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

import ma.marocsphere.core.auth.JwtService;
import ma.marocsphere.core.auth.PasswordConfig;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.auth.TokenBlacklistService;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.auth.dto.RegisterRequest;
import ma.marocsphere.modules.auth.dto.SessionResponse;
import ma.marocsphere.modules.clients.services.ClientService;
import ma.marocsphere.modules.cooperatives.models.Cooperative;
import ma.marocsphere.modules.cooperatives.services.CooperativeService;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.users.dto.AccountResponse;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.repositories.UserRepository;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Sign-up, login and logout. A successful sign-up or login returns a {@link Session}: the token
 * for the cookie and the body for the response.
 */
@Service
public class AuthService {

	/** The roles anyone can sign up as (legacy rule, kept). The others are created by an admin. */
	static final Set<Role> SELF_SERVICE = Set.of(Role.CLIENT, Role.ARTISAN, Role.GUIDE);

	/** Roles with no dashboard yet (D-18, D-36): they exist, but cannot sign in. */
	static final Set<Role> NO_DASHBOARD = Set.of(Role.DMC);

	public record Session(String token, SessionResponse body) {
	}

	private final UserRepository users;
	private final UserService userService;
	private final ClientService clients;
	private final ArtisanService artisans;
	private final GuideService guides;
	private final CooperativeService cooperatives;
	private final PasswordEncoder passwords;
	private final JwtService jwt;
	private final JwtDecoder jwtDecoder;
	private final TokenBlacklistService blacklist;
	private final MongoTemplate mongo;
	private final TransactionTemplate tx;

	/**
	 * Compared against when the email is unknown, so an unknown email takes as long as a wrong
	 * password and the response time does not reveal which accounts exist.
	 */
	private final String dummyHash;

	public AuthService(UserRepository users, UserService userService, ClientService clients, ArtisanService artisans,
			GuideService guides, CooperativeService cooperatives, PasswordEncoder passwords, JwtService jwt,
			JwtDecoder jwtDecoder, TokenBlacklistService blacklist, MongoTemplate mongo,
			PlatformTransactionManager transactionManager) {
		this.users = users;
		this.userService = userService;
		this.clients = clients;
		this.artisans = artisans;
		this.guides = guides;
		this.cooperatives = cooperatives;
		this.passwords = passwords;
		this.jwt = jwt;
		this.jwtDecoder = jwtDecoder;
		this.blacklist = blacklist;
		this.mongo = mongo;
		this.tx = new TransactionTemplate(transactionManager);
		this.dummyHash = passwords.encode("not-a-real-password-" + new ObjectId());
	}

	// ── Sign-up ──────────────────────────────────────────────────────────────

	/**
	 * Creates the account and its role profile in one transaction, then signs the user in (the
	 * legacy app did not; the new frontends send the user straight to their dashboard, D-36).
	 */
	public Session register(RegisterRequest req) {
		if (!SELF_SERVICE.contains(req.role())) {
			throw new AppException(ErrorCode.AUTH_ROLE_NOT_ALLOWED);
		}
		if (!PasswordConfig.fitsBcrypt(req.password())) {
			throw invalidField("password", "Password must be at most 72 bytes");
		}
		if (req.role() == Role.ARTISAN && req.artisan() == null) {
			throw invalidField("artisan", "Required for an artisan account");
		}
		String email = User.normaliseEmail(req.email());
		if (users.existsByEmail(email)) {
			throw new AppException(ErrorCode.AUTH_EMAIL_TAKEN);
		}

		// The id is chosen now so a cooperative typed at sign-up can name its creator. The
		// cooperative is resolved before the transaction (see CooperativeService#findOrCreate).
		String userId = new ObjectId().toHexString();
		String cooperativeId = req.role() == Role.ARTISAN ? resolveCooperative(req.artisan(), userId) : null;

		User user = new User();
		user.setId(userId);
		user.setCreatedAt(Instant.now());
		user.setEmail(email);
		user.setPasswordHash(passwords.encode(req.password()));
		user.setRole(req.role());
		user.setStatus(UserStatus.ENABLED);
		user.setFirstName(req.firstName().trim());
		user.setLastName(req.lastName().trim());
		user.setPhone(blankToNull(req.phone()));
		user.setNationality(blankToNull(req.nationality()));
		user.setPreferredLanguage(req.preferredLanguage() == null ? "fr" : req.preferredLanguage());

		try {
			tx.executeWithoutResult(status -> {
				users.insert(user);
				switch (req.role()) {
					case CLIENT -> clients.createFor(userId);
					case ARTISAN -> {
						RegisterRequest.ArtisanDetails a = req.artisan();
						artisans.createFor(userId, a.craftCategory().trim(), blankToNull(a.city()), cooperativeId,
								a.exportsAbroad());
					}
					case GUIDE -> guides.createFor(userId, req.guide() == null ? null : blankToNull(req.guide().city()),
							req.guide() == null ? null : req.guide().languages());
					default -> throw new IllegalStateException("not a self-service role: " + req.role());
				}
			});
		}
		catch (DuplicateKeyException taken) {
			throw new AppException(ErrorCode.AUTH_EMAIL_TAKEN);
		}
		catch (DataAccessException e) {
			// Two sign-ups with the same email at the same instant: the loser's transaction fails
			// with a write conflict rather than a duplicate key.
			if (users.existsByEmail(email)) {
				throw new AppException(ErrorCode.AUTH_EMAIL_TAKEN);
			}
			throw e;
		}
		return signIn(user);
	}

	private String resolveCooperative(RegisterRequest.ArtisanDetails a, String userId) {
		boolean byId = a.cooperativeId() != null && !a.cooperativeId().isBlank();
		boolean byName = a.cooperativeName() != null && !a.cooperativeName().isBlank();
		if (byId && byName) {
			throw invalidField("artisan.cooperativeName", "Give the cooperative found by search, or its name, not both");
		}
		if (byId) {
			return cooperatives.findById(a.cooperativeId().trim())
				.map(Cooperative::getId)
				.orElseThrow(() -> invalidField("artisan.cooperativeId", "No cooperative with this id"));
		}
		if (byName) {
			return cooperatives.findOrCreate(a.cooperativeName(), a.city(), userId)
				.map(Cooperative::getId)
				.orElseThrow(() -> invalidField("artisan.cooperativeName", "Cooperative name must contain letters"));
		}
		return null;
	}

	// ── Login / logout ───────────────────────────────────────────────────────

	public Session login(String rawEmail, String password) {
		User user = users.findByEmail(User.normaliseEmail(rawEmail)).orElse(null);
		if (user == null || user.getPasswordHash() == null) {
			passwords.matches(password, dummyHash);
			throw new AppException(ErrorCode.AUTH_INVALID_CREDENTIALS);
		}
		if (!passwords.matches(password, user.getPasswordHash())) {
			throw new AppException(ErrorCode.AUTH_INVALID_CREDENTIALS);
		}
		// Only after the password is right, so these answers do not reveal that an email exists.
		if (user.getStatus() == UserStatus.SUSPENDED) {
			throw new AppException(ErrorCode.AUTH_ACCOUNT_SUSPENDED);
		}
		if (user.getStatus() != UserStatus.ENABLED) {
			throw new AppException(ErrorCode.AUTH_INVALID_CREDENTIALS);
		}
		if (NO_DASHBOARD.contains(user.getRole())) {
			throw new AppException(ErrorCode.AUTH_ROLE_NO_DASHBOARD);
		}
		return signIn(user);
	}

	/**
	 * Ends the session behind this token: its {@code jti} is blacklisted until it would have
	 * expired. A missing, expired or already-invalid token is simply ignored: logout always
	 * succeeds, and the controller always clears the cookie.
	 */
	public void logout(String token) {
		if (token == null || token.isBlank()) {
			return;
		}
		try {
			Jwt decoded = jwtDecoder.decode(token);
			blacklist.revoke(decoded.getId(), decoded.getExpiresAt());
		}
		catch (JwtException ignored) {
			// Nothing to end.
		}
	}

	private Session signIn(User user) {
		Instant now = Instant.now();
		mongo.updateFirst(Query.query(Criteria.where("id").is(user.getId())), new Update().set("lastLoginAt", now),
				User.class);
		user.setLastLoginAt(now);
		JwtService.IssuedToken token = jwt.issue(user.getId(), user.getRole(), now);
		AccountResponse account = AccountResponse.of(user, userService.profileId(user).orElse(null));
		return new Session(token.value(), new SessionResponse(account, token.expiresAt()));
	}

	private static AppException invalidField(String field, String message) {
		return new AppException(ErrorCode.VALIDATION_ERROR, ErrorCode.VALIDATION_ERROR.defaultMessage(),
				Map.of("fields", Map.of(field, message)));
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}
}
