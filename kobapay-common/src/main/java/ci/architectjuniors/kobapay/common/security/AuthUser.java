package ci.architectjuniors.kobapay.common.security;

/** Authenticated caller rebuilt from the JWT claims, without any database lookup. */
public record AuthUser(Long id, Role role) {
}
