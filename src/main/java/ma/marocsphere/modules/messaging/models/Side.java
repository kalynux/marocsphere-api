package ma.marocsphere.modules.messaging.models;

/**
 * The two sides of a conversation: the key of its {@code unread} counters. A {@code DIRECT}
 * conversation has CLIENT and PROVIDER; a {@code SUPPORT} one has REQUESTER and SUPPORT (every
 * agent shares the SUPPORT side until one takes it).
 */
public enum Side {
	CLIENT, PROVIDER, REQUESTER, SUPPORT;

	public Side other() {
		return switch (this) {
			case CLIENT -> PROVIDER;
			case PROVIDER -> CLIENT;
			case REQUESTER -> SUPPORT;
			case SUPPORT -> REQUESTER;
		};
	}
}
