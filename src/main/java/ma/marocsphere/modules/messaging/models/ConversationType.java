package ma.marocsphere.modules.messaging.models;

/** Who talks (ADR-001 § 11, 3.7). {@code ASSISTANT} joins with the AI assistant (3.9). */
public enum ConversationType {

	/** A client and an artisan or guide (D-58). */
	DIRECT,

	/** A client, artisan or guide and the support team (D-58). */
	SUPPORT
}
