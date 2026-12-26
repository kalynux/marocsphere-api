package ma.marocsphere.modules.payouts.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.payouts.models.Earning;
import ma.marocsphere.modules.payouts.models.EarningStatus;
import ma.marocsphere.modules.payouts.models.PayoutStatus;

/** Earnings, payouts and payout accounts (3.12, D-67). Amounts in centimes. */
public final class PayoutDtos {

	private PayoutDtos() {
	}

	// ── Payout account ───────────────────────────────────────────────────────

	/**
	 * {@code rib}: 24 digits with a right check key ({@code PAYOUT_ACCOUNT_RIB_INVALID}); spaces are ignored. {@code currentPassword}: the account's password,
	 * so a stolen session cannot send the money elsewhere.
	 */
	public record AccountRequest(
			@NotBlank(message = "holderName is required") @Size(min = 2, max = 100, message = "holderName must be 2 to 100 characters") String holderName,
			@NotBlank(message = "bankName is required") @Size(min = 2, max = 100, message = "bankName must be 2 to 100 characters") String bankName,
			@NotBlank(message = "rib is required") @Pattern(regexp = "^[0-9 ]{24,40}$", message = "rib must be 24 digits") String rib,
			@NotBlank(message = "currentPassword is required") String currentPassword) {
	}

	/** {@code rib}: masked ({@code ********************1234}) unless the reader may make payouts. */
	public record AccountView(String holderName, String bankName, String rib, String ribLast4, boolean masked,
			Instant updatedAt) {
	}

	// ── Earnings ─────────────────────────────────────────────────────────────

	public record EarningView(String id, ProviderType beneficiaryType, String beneficiaryId, Earning.SourceType sourceType,
			String reservationId, String orderId, String reference, String adjusts, String currency, long gross,
			BigDecimal commissionPercent, long commission, long net, long refunded, EarningStatus status,
			Instant holdUntil, String payoutId, Instant releasedAt, Instant paidAt, Instant createdAt) {
	}

	/** Per currency. {@code available}: released and not yet in a payout. */
	public record Summary(String currency, long held, long available, long inPayout, long paid) {
	}

	/** What one artisan or guide is owed now. {@code hasAccount}: a payout can be made. */
	public record Due(ProviderType beneficiaryType, String beneficiaryId, String beneficiaryName, String currency,
			long amount, int earnings, boolean hasAccount) {
	}

	// ── Payouts ──────────────────────────────────────────────────────────────

	public record CreateRequest(@NotNull(message = "beneficiaryType is required") ProviderType beneficiaryType,
			@NotBlank(message = "beneficiaryId is required") String beneficiaryId) {
	}

	public record MarkPaidRequest(
			@NotBlank(message = "bankReference is required") @Size(max = 100, message = "bankReference must be at most 100 characters") String bankReference) {
	}

	public record MarkFailedRequest(
			@NotBlank(message = "reason is required") @Size(max = 500, message = "reason must be at most 500 characters") String reason) {
	}

	public record PayoutView(String id, String reference, ProviderType beneficiaryType, String beneficiaryId,
			String beneficiaryName, long amount, String currency, List<String> earningIds, AccountView account,
			PayoutStatus status, String bankReference, String failureReason, Instant createdAt, Instant paidAt,
			Instant failedAt) {
	}

	/** A beneficiary the run could not pay, and why ({@code PAYOUT_ACCOUNT_MISSING}, ...). */
	public record Skipped(ProviderType beneficiaryType, String beneficiaryId, String beneficiaryName, long amount,
			String reason) {
	}

	public record RunResult(List<PayoutView> created, List<Skipped> skipped) {
	}
}
