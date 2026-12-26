package ma.marocsphere.modules.payouts.services;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.payouts.dto.PayoutDtos;
import ma.marocsphere.modules.payouts.events.PayoutEvents;
import ma.marocsphere.modules.payouts.models.Payout;
import ma.marocsphere.modules.payouts.models.PayoutAccount;
import ma.marocsphere.modules.payouts.models.Rib;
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
	private final PayoutRibs ribs;
	private final UserService users;
	private final ApplicationEventPublisher events;
	private final Transactions transactions;

	public PayoutAccountService(PayoutAccountRepository accounts, PayoutRibs ribs, UserService users,
			ApplicationEventPublisher events, Transactions transactions) {
		this.accounts = accounts;
		this.ribs = ribs;
		this.users = users;
		this.events = events;
		this.transactions = transactions;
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
		String rib = Rib.digits(req.rib());
		if (!Rib.isComplete(rib)) {
			throw UserService.invalidField("rib", "rib must be 24 digits");
		}
		if (!Rib.hasRightKey(rib)) {
			throw new AppException(ErrorCode.PAYOUT_ACCOUNT_RIB_INVALID);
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
		account.setRibEncrypted(ribs.encrypt(rib, who.type(), who.id()));
		account.setRibLast4(Rib.last4(rib));
		PayoutAccount changed = account;
		try {
			return transactions.write(() -> {
				PayoutAccount saved = accounts.save(changed);
				events.publishEvent(new PayoutEvents.AccountChanged(saved, first));
				return saved;
			});
		}
		catch (OptimisticLockingFailureException | DuplicateKeyException ex) {
			throw new AppException(ErrorCode.CONFLICT, "The payout account changed meanwhile: reload it and try again");
		}
	}

	/** A closed artisan's or guide's bank details go (their payouts keep their own copy). */
	@EventListener
	public void onAccountEnabledChanged(AccountEnabledChanged event) {
		if (!event.enabled() && (event.role() == Role.ARTISAN || event.role() == Role.GUIDE)
				&& users.findById(event.userId()).map(u -> u.getStatus() == UserStatus.CLOSED).orElse(false)) {
			accounts.deleteByUserId(event.userId());
		}
	}

	/** For the artisan or guide, and for staff who cannot make payouts: decrypts nothing. */
	public static PayoutDtos.AccountView masked(PayoutAccount a) {
		return a == null ? null : masked(a.snapshot(), a.getUpdatedAt());
	}

	public static PayoutDtos.AccountView masked(Payout.Account a, Instant updatedAt) {
		if (a == null) {
			return null;
		}
		return new PayoutDtos.AccountView(a.holderName(), a.bankName(), Rib.masked(a.ribLast4()), a.ribLast4(), true,
				updatedAt);
	}
}
