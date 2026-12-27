package ma.marocsphere.modules.users.events;

/**
 * Published by {@code UserService} when an account and its profile are inserted, at sign-up or by staff,
 * inside the same transaction: what a listener writes is saved with the account, or not at all.
 */
public record AccountCreated(String userId) {
}
