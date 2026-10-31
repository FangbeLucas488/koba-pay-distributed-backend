package ci.architectjuniors.kobapay.transmngt.configuration;

/** Utilisateur authentifié, reconstruit depuis le jeton JWT (aucun appel à user-wallet-service). */
public record AuthUser(Long id, Role role) {
}
