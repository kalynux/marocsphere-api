package ma.marocsphere.modules.payouts.services;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.payouts.dto.PayoutDtos;
import ma.marocsphere.modules.payouts.events.PayoutEvents;
import ma.marocsphere.modules.payouts.models.Payout;
import ma.marocsphere.modules.payouts.models.PayoutAccount;
import ma.marocsphere.modules.payouts.repositories.PayoutAccountRepository;
import ma.marocsphere.modules.users.events.AccountEnabledChanged;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;

/**
 * The bank account each artisan and guide is paid on (3.12, D-67). Saving it asks for the
 * account's password and tells the owner (a notification), so a stolen session cannot quietly
 * send the money elsewhere.
 */
@Service
public class PayoutAccountService {

	private final PayoutAccountRepository accounts;
	private final UserService users;
	private final ApplicationEventPublisher events;

	public PayoutAccountService(PayoutAccountRepository accounts, UserService users, ApplicationEventPublisher events) {
		this.accounts = accounts;
		this.users = users;
		this.events = events;
	}

	public Optional<PayoutAccount> find(ProviderType type, String beneficiaryId) {
		return accounts.findByBeneficiaryTypeAndBeneficiaryId(type, beneficiaryId);
	}

	/** Which of these artisans and guides have a bank account. */
	public Set<String> withAccount(Collection<String> beneficiaryIds) {
		return accounts.findByBeneficiaryIdIn(beneficiaryIds)
			.stream()
			.map(PayoutAccount::getBeneficiaryId)
			.collect(Collectors.toSet());
	}

	public PayoutAccount save(Beneficiaries.Ref who, PayoutDtos.AccountRequest req) {
		if (!users.passwordMatches(users.requireById(who.userId()), req.currentPassword())) {
			throw new AppException(ErrorCode.AUTH_WRONG_PASSWORD);
		}
		String rib = req.rib().replace(" ", "");
		if (!rib.matches("\\d{24}")) {
			throw UserService.invalidField("rib", "rib must be 24 digits");
		}
		PayoutAccount account = find(who.type(), who.id()).orElse(null);
		boolean first = account == null;
		if (first) {
			account = new PayoutAccount();
			account.setBeneficiaryType(who.type());
			account.setBeneficiaryId(who.id());
			account.setUserId(who.userId());
		}
		account.setHolderName(req.holderName().strip());
		account.setBankName(req.bankName().strip());
		account.setRib(rib);
		PayoutAccount saved;
		try {
			saved = accounts.save(account);
		}
		catch (OptimisticLockingFailureException | DuplicateKeyException ex) {
			throw new AppException(ErrorCode.CONFLICT, "The payout account changed meanwhile: reload it and try again");
		}
		events.publishEvent(new PayoutEvents.AccountChanged(saved, first));
		return saved;
	}

	/** A closed artisan's or guide's bank details go (their payouts keep their own copy). */
	@EventListener
	public void onAccountEnabledChanged(AccountEnabledChanged event) {
		if (!event.enabled() && (event.role() == Role.ARTISAN || event.role() == Role.GUIDE)
				&& users.findById(event.userId()).map(u -> u.getStatus() == UserStatus.CLOSED).orElse(false)) {
			accounts.deleteByUserId(event.userId());
		}
	}

	public static PayoutDtos.AccountView view(PayoutAccount a, boolean full) {
		return a == null ? null : view(a.snapshot(), a.getUpdatedAt(), full);
	}

	public static PayoutDtos.AccountView view(Payout.Account a, Instant updatedAt, boolean full) {
		if (a == null) {
			return null;
		}
		String last4 = a.rib() == null || a.rib().length() < 4 ? null : a.rib().substring(a.rib().length() - 4);
		String rib = full || a.rib() == null ? a.rib() : "*".repeat(a.rib().length() - 4) + last4;
		return new PayoutDtos.AccountView(a.holderName(), a.bankName(), rib, last4, !full, updatedAt);
	}
}
