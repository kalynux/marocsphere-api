package ma.marocsphere.modules.users.events;

import ma.marocsphere.core.auth.Role;

/**
 * Published by {@code UserService} when an account is suspended ({@code enabled} false),
 * reactivated (true) or closed (false), inside the same transaction. Modules that keep a copy of
 * "this account is enabled" (the catalog's {@code products.artisanEnabled}) listen for it, so
 * {@code users} never has to know them.
 */
public record AccountEnabledChanged(String userId, Role role, boolean enabled) {
}
