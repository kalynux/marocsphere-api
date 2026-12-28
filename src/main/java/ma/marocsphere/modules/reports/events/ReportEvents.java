package ma.marocsphere.modules.reports.events;

import ma.marocsphere.modules.reports.models.ReportCase;

/** What the reports tell the other modules (P3.4). */
public final class ReportEvents {

	private ReportEvents() {
	}

	/** Staff decided about an item, told in the transaction that does it: each person who reported it is told. */
	public record Decided(ReportCase reportCase) {
	}
}
