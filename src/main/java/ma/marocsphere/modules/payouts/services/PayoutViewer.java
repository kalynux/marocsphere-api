package ma.marocsphere.modules.payouts.services;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import ma.marocsphere.modules.payouts.dto.PayoutDtos;
import ma.marocsphere.modules.payouts.models.Earning;
import ma.marocsphere.modules.payouts.models.Payout;
import org.springframework.stereotype.Component;

/** Earnings and payouts as the API shows them (3.12). */
@Component
public class PayoutViewer {

	private final Beneficiaries beneficiaries;

	public PayoutViewer(Beneficiaries beneficiaries) {
		this.beneficiaries = beneficiaries;
	}

	public static PayoutDtos.EarningView earning(Earning e) {
		return new PayoutDtos.EarningView(e.getId(), e.getBeneficiaryType(), e.getBeneficiaryId(), e.getSource().type(),
				e.getReservationId(), e.getOrderId(), e.getReference(), e.getAdjusts(), e.getCurrency(), e.getGross(),
				e.getCommissionPercent(), e.getCommission(), e.getNet(), e.getRefunded(), e.getStatus(), e.getHoldUntil(),
				e.getPayoutId(), e.getReleasedAt(), e.getPaidAt(), e.getCreatedAt());
	}

	public static List<PayoutDtos.EarningView> earnings(Collection<Earning> list) {
		return list.stream().map(PayoutViewer::earning).toList();
	}

	/** {@code fullRib}: only for staff who can make payouts. */
	public List<PayoutDtos.PayoutView> payouts(List<Payout> list, boolean fullRib) {
		Map<String, String> names = beneficiaries
			.names(list.stream().map(Payout::getBeneficiaryUserId).collect(Collectors.toSet()));
		return list.stream().map(p -> payout(p, names.get(p.getBeneficiaryUserId()), fullRib)).toList();
	}

	public PayoutDtos.PayoutView payout(Payout p, boolean fullRib) {
		return payout(p, beneficiaries.names(Set.of(p.getBeneficiaryUserId())).get(p.getBeneficiaryUserId()), fullRib);
	}

	/** For the artisan or guide paid: their own name is not repeated, the RIB is masked. */
	public static PayoutDtos.PayoutView own(Payout p) {
		return payout(p, null, false);
	}

	private static PayoutDtos.PayoutView payout(Payout p, String name, boolean fullRib) {
		return new PayoutDtos.PayoutView(p.getId(), p.getReference(), p.getBeneficiaryType(), p.getBeneficiaryId(), name,
				p.getAmount(), p.getCurrency(), p.getEarningIds(),
				PayoutAccountService.view(p.getAccount(), null, fullRib), p.getStatus(), p.getBankReference(),
				p.getFailureReason(), p.getCreatedAt(), p.getPaidAt(), p.getFailedAt());
	}

	public Map<String, String> names(Collection<String> userIds) {
		return beneficiaries.names(userIds);
	}
}
