package ma.marocsphere.modules.payouts.controllers;

import java.util.List;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.payouts.dto.PayoutDtos;
import ma.marocsphere.modules.payouts.models.Earning;
import ma.marocsphere.modules.payouts.models.EarningStatus;
import ma.marocsphere.modules.payouts.models.Payout;
import ma.marocsphere.modules.payouts.models.PayoutStatus;
import ma.marocsphere.modules.payouts.services.Beneficiaries;
import ma.marocsphere.modules.payouts.services.EarningService;
import ma.marocsphere.modules.payouts.services.PayoutAccountService;
import ma.marocsphere.modules.payouts.services.PayoutService;
import ma.marocsphere.modules.payouts.services.PayoutViewer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;

/** What the artisan's and the guide's money routes share (3.12): both controllers are this. */
class ProviderPayouts {

	private static final Sort NEWEST = Sort.by(Sort.Direction.DESC, "createdAt", "_id");

	private final ProviderType type;
	private final Beneficiaries beneficiaries;
	private final EarningService earnings;
	private final PayoutService payouts;
	private final PayoutAccountService accounts;

	ProviderPayouts(ProviderType type, Beneficiaries beneficiaries, EarningService earnings, PayoutService payouts,
			PayoutAccountService accounts) {
		this.type = type;
		this.beneficiaries = beneficiaries;
		this.earnings = earnings;
		this.payouts = payouts;
		this.accounts = accounts;
	}

	ApiResponse<List<PayoutDtos.EarningView>> earnings(String userId, PageQuery paging, EarningStatus status) {
		Beneficiaries.Ref me = beneficiaries.own(type, userId);
		Page<Earning> page = earnings.page(new EarningService.Filter(type, me.id(), status, null, null, null),
				paging.pageable(NEWEST));
		return ApiResponse.page(PayoutViewer.earnings(page.getContent()), PageMeta.from(page));
	}

	ApiResponse<List<PayoutDtos.Summary>> summary(String userId) {
		Beneficiaries.Ref me = beneficiaries.own(type, userId);
		return ApiResponse.ok(earnings.summary(type, me.id())
			.stream()
			.map(s -> new PayoutDtos.Summary(s.currency(), s.held(), s.available(), s.inPayout(), s.paid()))
			.toList());
	}

	ApiResponse<List<PayoutDtos.PayoutView>> payouts(String userId, PageQuery paging, PayoutStatus status) {
		Beneficiaries.Ref me = beneficiaries.own(type, userId);
		Page<Payout> page = payouts.page(type, me.id(), status, paging.pageable(NEWEST));
		return ApiResponse.page(page.getContent().stream().map(PayoutViewer::own).toList(), PageMeta.from(page));
	}

	ApiResponse<PayoutDtos.PayoutView> payout(String userId, String id) {
		Beneficiaries.Ref me = beneficiaries.own(type, userId);
		Payout p = payouts.require(id);
		if (p.getBeneficiaryType() != type || !me.id().equals(p.getBeneficiaryId())) {
			throw new AppException(ErrorCode.NOT_FOUND, "Payout not found");
		}
		return ApiResponse.ok(PayoutViewer.own(p));
	}

	/** {@code data} null: no account yet. */
	ApiResponse<PayoutDtos.AccountView> account(String userId) {
		Beneficiaries.Ref me = beneficiaries.own(type, userId);
		return ApiResponse.ok(PayoutAccountService.view(accounts.find(type, me.id()).orElse(null), false));
	}

	ApiResponse<PayoutDtos.AccountView> saveAccount(String userId, PayoutDtos.AccountRequest body) {
		return ApiResponse.ok(PayoutAccountService.view(accounts.save(beneficiaries.own(type, userId), body), false));
	}
}
