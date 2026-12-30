package ma.marocsphere.modules.reports.services;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.modules.messaging.models.Message;
import ma.marocsphere.modules.reports.dto.ReportDtos;
import ma.marocsphere.modules.reports.models.ReportCase;
import ma.marocsphere.modules.reports.models.ReportItemType;
import ma.marocsphere.modules.reviews.services.ReviewViewer;
import ma.marocsphere.modules.staff.services.StaffAccess;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.stereotype.Component;

/** Builds the staff views of the reports; a list costs one lookup of accounts. */
@Component
public class ReportCaseViewer {

	private final UserService users;
	private final ReportedItems items;
	private final StaffAccess staff;

	public ReportCaseViewer(UserService users, ReportedItems items, StaffAccess staff) {
		this.users = users;
		this.items = items;
		this.staff = staff;
	}

	public List<ReportDtos.CaseRow> rows(List<ReportCase> list) {
		Map<String, User> people = users.findByIds(list.stream().map(ReportCase::getOwnerUserId).toList());
		return list.stream().map(c -> {
			User owner = people.get(c.getOwnerUserId());
			return new ReportDtos.CaseRow(c.getId(), c.getItemType(), c.getItemId(), title(c),
					new ReportDtos.OwnerRef(c.getOwnerUserId(), owner == null ? null : owner.getRole(),
							ReviewViewer.fullName(owner), owner == null ? null : owner.getStatus()),
					c.getReports().size(), c.getReports().stream().map(ReportCase.Report::reason).distinct().toList(),
					c.getFirstReportedAt(), c.getLastReportedAt(), c.isOpen(), decision(c));
		}).toList();
	}

	public ReportDtos.CaseView view(ReportCase c) {
		Map<String, User> people = users.findByIds(Stream
			.concat(Stream.of(c.getOwnerUserId()), c.getReports().stream().map(ReportCase.Report::reporterUserId))
			.toList());
		User owner = people.get(c.getOwnerUserId());
		boolean privateText = c.getItemType() == ReportItemType.MESSAGE
				|| c.getItemType() == ReportItemType.TRIP_MESSAGE;
		boolean withheld = privateText && !staff.has(Permission.REPORTED_CONVERSATIONS_VIEW);
		if (privateText && !withheld) {
			staff.requireAudited(Permission.REPORTED_CONVERSATIONS_VIEW);
		}
		List<ReportDtos.CopyView> copies = withheld ? List.of()
				: c.getCopies()
					.stream()
					.map(copy -> new ReportDtos.CopyView(copy.title(), copy.text(), copy.rating()))
					.toList();
		return new ReportDtos.CaseView(c.getId(), c.getItemType(), c.getItemId(), items.stateOf(c),
				new ReportDtos.Owner(c.getOwnerUserId(), owner == null ? null : owner.getRole(),
						owner == null ? null : users.profileId(owner).orElse(null), ReviewViewer.fullName(owner),
						owner == null ? null : owner.getEmail(), owner == null ? null : owner.getStatus()),
				copies, withheld, c.getReports().size(),
				c.getReports().stream().map(r -> line(r, people.get(r.reporterUserId()))).toList(),
				c.getFirstReportedAt(), c.getLastReportedAt(), c.isOpen(), decision(c), c.getErasedAt());
	}

	public List<ReportDtos.CaseMessage> messages(ReportCase c, List<Message> list) {
		Map<String, User> people = users.findByIds(list.stream().map(Message::getSenderUserId).distinct().toList());
		return list.stream()
			.map(m -> new ReportDtos.CaseMessage(m.getId(), m.getSenderRole(), m.getSenderUserId(),
					ReviewViewer.fullName(people.get(m.getSenderUserId())), m.getBody(),
					m.getId().equals(c.getItemId()), m.getCreatedAt()))
			.toList();
	}

	private static ReportDtos.ReportLine line(ReportCase.Report r, User who) {
		return new ReportDtos.ReportLine(new ReportDtos.Reporter(r.reporterUserId(), r.reporterRole(),
				ReviewViewer.fullName(who), who == null ? null : who.getEmail()), r.reason(), r.note(), r.createdAt());
	}

	private static ReportDtos.DecisionView decision(ReportCase c) {
		ReportCase.Decision d = c.getDecision();
		return d == null ? null : new ReportDtos.DecisionView(d.action(), d.reason(), d.byUserId(), d.at());
	}

	/** The latest one reported. */
	private static String title(ReportCase c) {
		return c.getCopies()
			.reversed()
			.stream()
			.map(ReportCase.Copy::title)
			.filter(Objects::nonNull)
			.findFirst()
			.orElse(null);
	}
}
