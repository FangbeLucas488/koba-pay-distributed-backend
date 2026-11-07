package ci.architectjuniors.kobapay.transmngt.configuration;

import ci.architectjuniors.kobapay.transmngt.configuration.properties.KeycloakClientProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.InMemoryOAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;

/**
 * OAuth2 client setup (client credentials grant): this service is itself the "user" of
 * user-wallet-service, so there is no login redirect, only a machine-to-machine token request.
 *
 * <p>Spring Security asks Keycloak for a token the first time one is needed, keeps it in memory,
 * and asks again only when it is about to expire.
 */
@Configuration
@EnableConfigurationProperties(KeycloakClientProperties.class)
public class OAuth2ClientConfig {

    /**
     * Id of the registration used to call user-wallet-service.
     */
    public static final String WALLET_REGISTRATION_ID = "user-wallet-service";

    // Client scopes of the realm, granted by Keycloak only to this service account (see keycloak/kobapay-realm.json).
    static final String SCOPE_WALLET_CREDIT = "wallet:credit";
    static final String SCOPE_WALLET_DEBIT = "wallet:debit";

    @Bean
    ClientRegistrationRepository clientRegistrationRepository(KeycloakClientProperties properties) {
        ClientRegistration wallet = ClientRegistration.withRegistrationId(WALLET_REGISTRATION_ID)
                .clientId(properties.clientId())
                .clientSecret(properties.clientSecret())
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_POST)
                .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
                .tokenUri(properties.tokenUri())
                .scope(SCOPE_WALLET_CREDIT, SCOPE_WALLET_DEBIT)
                .build();
        return new InMemoryClientRegistrationRepository(wallet);
    }

    /**
     * Manager usable outside an HTTP request context (unlike the default one, which is tied to the
     * request's user session): tokens are cached per service identity, not per end user.
     */
    @Bean
    OAuth2AuthorizedClientManager walletAuthorizedClientManager(ClientRegistrationRepository registrations) {
        var manager = new AuthorizedClientServiceOAuth2AuthorizedClientManager(registrations,
                new InMemoryOAuth2AuthorizedClientService(registrations));
        manager.setAuthorizedClientProvider(OAuth2AuthorizedClientProviderBuilder.builder()
                .clientCredentials()
                .build());
        return manager;
    }
}
