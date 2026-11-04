package ci.architectjuniors.kobapay.transmngt.service;

import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.stereotype.Component;

import ci.architectjuniors.kobapay.transmngt.configuration.OAuth2ClientConfig;
import ci.architectjuniors.kobapay.transmngt.exception.UserWalletUnavailableException;

/**
 * Supplies the OAuth2 access token that authenticates this service to user-wallet-service on its
 * internal routes (credit and debit).
 *
 * <p>The token comes from auth-server (client credentials grant), is cached by Spring Security and
 * renewed automatically shortly before it expires. This call may block on the network, so it must not
 * run on a reactive thread.
 */
@Component
public class ServiceAccessTokenProvider {

    /** Name under which the token is cached: the identity of this service, not an end user. */
    private static final String PRINCIPAL = "transaction-management-service";
    private static final String INVALID_CLIENT = "invalid_client";

    private final OAuth2AuthorizedClientManager authorizedClientManager;

    public ServiceAccessTokenProvider(OAuth2AuthorizedClientManager authorizedClientManager) {
        this.authorizedClientManager = authorizedClientManager;
    }

    /** @return the raw JWT to send as {@code Authorization: Bearer ...} */
    public String bearerToken() {
        OAuth2AuthorizeRequest request = OAuth2AuthorizeRequest
                .withClientRegistrationId(OAuth2ClientConfig.WALLET_REGISTRATION_ID)
                .principal(PRINCIPAL)
                .build();
        OAuth2AuthorizedClient client;
        try {
            client = authorizedClientManager.authorize(request);
        } catch (OAuth2AuthorizationException e) {
            // Wrong client id or secret is a configuration error: retrying will not help.
            boolean retryable = !INVALID_CLIENT.equals(e.getError().getErrorCode());
            throw new UserWalletUnavailableException(
                    "Impossible d'obtenir un jeton d'accès auprès du serveur d'autorisation", e, retryable);
        }
        if (client == null) {
            throw new UserWalletUnavailableException(
                    "Le serveur d'autorisation n'a fourni aucun jeton d'accès", null, true);
        }
        return client.getAccessToken().getTokenValue();
    }
}
