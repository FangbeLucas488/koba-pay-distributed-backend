package ci.architectjuniors.kobapay.transmngt.configuration;

/** Authenticated user reconstructed from the JWT without calling user-wallet-service. */
public record AuthUser(Long id, Role role) {
}
