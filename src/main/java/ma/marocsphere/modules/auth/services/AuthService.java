package ma.marocsphere.modules.auth.services;

import java.time.Instant;
import java.util.Set;

import ma.marocsphere.core.auth.JwtService;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.auth.TokenBlacklistService;
import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.auth.dto.RegisterRequest;
import ma.marocsphere.modules.auth.dto.SessionResponse;
import ma.marocsphere.modules.clients.services.ClientService;
import ma.marocsphere.modules.cooperatives.services.CooperativeService;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.users.dto.AccountFields;
import ma.marocsphere.modules.users.dto.AccountResponse;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.repositories.UserRepository;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;

/**
 * Sign-up, login, logout and password change. A successful one returns a {@link Session}: the
 * token for the cookie and the body for the response.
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
	private final LoginGuard guard;
	private final PasswordChanges changes;
	private final Transactions transactions;

	/**
	 * Compared against when the email is unknown, so an unknown email takes as long as a wrong
	 * password and the response time does not reveal which accounts exist.
	 */
	private final String dummyHash;

	public AuthService(UserRepository users, UserService userService, ClientService clients, ArtisanService artisans,
			GuideService guides, CooperativeService cooperatives, PasswordEncoder passwords, JwtService jwt,
			JwtDecoder jwtDecoder, TokenBlacklistService blacklist, MongoTemplate mongo,
			LoginGuard guard, PasswordChanges changes, Transactions transactions) {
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
		this.guard = guard;
		this.changes = changes;
		this.transactions = transactions;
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
		if (req.role() == Role.ARTISAN && req.artisan() == null) {
			throw UserService.invalidField("artisan", "Required for an artisan account");
		}
		String email = User.normaliseEmail(req.email());
		if (users.existsByEmail(email)) {
			throw new AppException(ErrorCode.AUTH_EMAIL_TAKEN);
		}
		User user = userService.newUser(email, req.password(), req.role(), new AccountFields(req.firstName(),
				req.lastName(), req.phone(), req.nationality(), req.preferredLanguage()));
		String userId = user.getId();

		// Resolved before the transaction, with the new id as creator (see CooperativeService#findOrCreate).
		RegisterRequest.ArtisanDetails a = req.artisan();
		String cooperativeId = req.role() == Role.ARTISAN
				? cooperatives.resolveForArtisan(a.cooperativeId(), a.cooperativeName(), a.city(), userId, "artisan.")
				: null;

		userService.insertWithProfile(user, () -> {
			switch (req.role()) {
				case CLIENT -> clients.createFor(userId);
				case ARTISAN -> artisans.createFor(userId, a.craftCategory().trim(), blankToNull(a.city()), cooperativeId,
						a.exportsAbroad());
				case GUIDE -> guides.createFor(userId, req.guide() == null ? null : blankToNull(req.guide().city()),
						req.guide() == null ? null : req.guide().languages());
				default -> throw new IllegalStateException("not a self-service role: " + req.role());
			}
		});
		return signIn(user, Instant.now());
	}

	// ── Login / logout ───────────────────────────────────────────────────────

	/** @throws ma.marocsphere.core.ratelimit.RateLimitedException too many wrong passwords on this address (D-82) */
	public Session login(String rawEmail, String password) {
		int wrong = guard.countTry(rawEmail);
		User user = users.findByEmail(User.normaliseEmail(rawEmail)).orElse(null);
		if (user == null || user.getPasswordHash() == null) {
			passwords.matches(password, dummyHash);
			throw new AppException(ErrorCode.AUTH_INVALID_CREDENTIALS);
		}
		if (!passwords.matches(password, user.getPasswordHash())) {
			guard.tellOwner(user, wrong);
			throw new AppException(ErrorCode.AUTH_INVALID_CREDENTIALS);
		}
		guard.forget(rawEmail);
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
		Instant now = Instant.now();
		// Only while the password read above is still the account's: one replaced meanwhile opens nothing (D-83).
		boolean current = mongo.updateFirst(
				Query.query(Criteria.where("id").is(user.getId()).and("passwordHash").is(user.getPasswordHash())),
				new Update().set("lastLoginAt", now), User.class).getMatchedCount() > 0;
		if (!current) {
			throw new AppException(ErrorCode.AUTH_INVALID_CREDENTIALS);
		}
		user.setLastLoginAt(now);
		return signIn(user, now);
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

	// ── Password ─────────────────────────────────────────────────────────────

	/**
	 * Checks the current password, sets the new one, and ends every session opened before (the
	 * token check refuses tokens older than {@code passwordChangedAt}). A mail tells the account's
	 * owner (D-83). Returns a fresh session for this device.
	 */
	public Session changePassword(String userId, String currentPassword, String newPassword) {
		return transactions.writeAgainOnConflict(() -> {
			User user = userService.requireById(userId);
			if (!userService.passwordMatches(user, currentPassword)) {
				throw new AppException(ErrorCode.AUTH_WRONG_PASSWORD);
			}
			return signIn(user, changes.replace(user, newPassword));
		});
	}

	/**
	 * Tokens carry whole seconds and a password change refuses those older than the second after
	 * it, so a session opened in that same second is dated at the change: it stays valid.
	 */
	private Session signIn(User user, Instant issuedAt) {
		Instant changedAt = user.getPasswordChangedAt();
		Instant iat = changedAt != null && changedAt.isAfter(issuedAt) ? changedAt : issuedAt;
		JwtService.IssuedToken token = jwt.issue(user.getId(), user.getRole(), iat);
		AccountResponse account = AccountResponse.of(user, userService.profileId(user).orElse(null));
		return new Session(token.value(), new SessionResponse(account, token.expiresAt()));
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}
}
