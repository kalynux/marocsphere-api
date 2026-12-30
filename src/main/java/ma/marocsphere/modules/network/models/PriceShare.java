package ma.marocsphere.modules.network.models;

import java.time.LocalDate;

/**
 * What one of those who make a departure is paid (D-216). {@code amount}: in MAD minor units, for the group or for each
 * person. {@code shown}: they agreed in writing that travellers read it. {@code paidOn}: the agency paid it, null before.
 */
public record PriceShare(Role role, long amount, Per per, boolean shown, LocalDate paidOn) {

	/** In the order of the pages. */
	public enum Role {
		GUIDE, WORKSHOP, ANIMATOR, AGENCY,
		/** The host, the ambassador or the site who sent the traveller. */
		PROPOSER, PLATFORM;

		/** Waits for the ministry's answer: {@code NetworkProperties}. */
		public boolean isCommission() {
			return this == PROPOSER || this == PLATFORM;
		}
	}

	public enum Per {
		GROUP, PERSON
	}

	public long forPeople(int people) {
		return per == Per.GROUP ? amount : amount * people;
	}

	public PriceShare paid(LocalDate on) {
		return new PriceShare(role, amount, per, shown, on);
	}
}
