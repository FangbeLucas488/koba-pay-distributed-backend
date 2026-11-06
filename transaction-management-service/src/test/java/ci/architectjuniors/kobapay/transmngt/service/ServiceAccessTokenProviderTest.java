package ci.architectjuniors.kobapay.transmngt.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.security.oauth2.core.OAuth2Error;

import ci.architectjuniors.kobapay.transmngt.exception.UserWalletUnavailableException;

class ServiceAccessTokenProviderTest {

    private final OAuth2AuthorizedClientManager manager = mock(OAuth2AuthorizedClientManager.class);
    private final ServiceAccessTokenProvider provider = new ServiceAccessTokenProvider(manager);

    @Test
    void bearerToken_returnsTheRawTokenFromTheAuthorizedClient() {
        ClientRegistration registration = ClientRegistration.withRegistrationId("user-wallet-service")
                .clientId("transaction-management-service").clientSecret("secret")
                .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
                .tokenUri("http://localhost:9000/oauth2/token").build();
        OAuth2AccessToken token = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "the-jwt",
                Instant.now(), Instant.now().plusSeconds(300));
        when(manager.authorize(any())).thenReturn(
                new OAuth2AuthorizedClient(registration, "transaction-management-service", token));

        assertThat(provider.bearerToken()).isEqualTo("the-jwt");
    }

    @Test
    void bearerToken_wrongClientCredentials_isNotRetryable() {
        when(manager.authorize(any())).thenThrow(new OAuth2AuthorizationException(new OAuth2Error("invalid_client")));

        assertThatThrownBy(provider::bearerToken)
                .isInstanceOfSatisfying(UserWalletUnavailableException.class, e -> assertThat(e.isRetryable()).isFalse());
    }

    @Test
    void bearerToken_authServerDown_isRetryable() {
        when(manager.authorize(any())).thenThrow(new OAuth2AuthorizationException(new OAuth2Error("invalid_token_response")));

        assertThatThrownBy(provider::bearerToken)
                .isInstanceOfSatisfying(UserWalletUnavailableException.class, e -> assertThat(e.isRetryable()).isTrue());
    }
}
