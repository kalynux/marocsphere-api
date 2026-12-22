package ma.marocsphere.modules.users.models;

/** ADR-001 § 1. Only {@code ENABLED} accounts can sign in or keep using a token. */
public enum UserStatus {
	ENABLED,
	SUSPENDED,
	/** Closed and anonymised (D-38). Never re-opened: the identifiers are gone. */
	CLOSED
}
