package ma.marocsphere.modules.messaging.controllers;

import org.springframework.data.domain.Sort;

/** Every conversation list: the most recent activity first. */
final class ConversationSorts {

	static final Sort RECENT = Sort.by(Sort.Order.desc("lastActivityAt"), Sort.Order.desc("_id"));

	private ConversationSorts() {
	}
}
