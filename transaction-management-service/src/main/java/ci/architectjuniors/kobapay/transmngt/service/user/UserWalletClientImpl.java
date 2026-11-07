package ci.architectjuniors.kobapay.transmngt.service.user;

import ci.architectjuniors.kobapay.common.exception.BusinessRuleException;
import ci.architectjuniors.kobapay.common.exception.InsufficientBalanceException;
import ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException;
import ci.architectjuniors.kobapay.transmngt.configuration.UserWalletClientProperties;
import ci.architectjuniors.kobapay.transmngt.exception.RemoteError;
import ci.architectjuniors.kobapay.transmngt.exception.UserWalletUnavailableException;
import ci.architectjuniors.kobapay.transmngt.model.dto.BalanceChangeRequest;
import ci.architectjuniors.kobapay.transmngt.model.dto.WalletView;
import ci.architectjuniors.kobapay.transmngt.service.ServiceAccessTokenProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Calls user-wallet-service through Spring's {@link WebClient} (Reactor Netty).
 *
 * <p>
 * Reactive pipelines are built by each method and become blocking only in {@link #call(Mono)}.
 * This service uses Spring MVC (one thread per request), so calling {@code block()} there is
 * intentional.
 *
 * <p>
 * Two kinds of authentication are used: reads forward the caller's JWT, so user-wallet-service applies
 * its own access rules to that user; balance changes use the internal route with the OAuth2 access
 * token of this service (client credentials, scopes {@code wallet:credit} / {@code wallet:debit}),
 * never with the caller's JWT.
 */
@Slf4j
@Component
public class UserWalletClientImpl implements UserWalletClient {

    private static final String WALLET_RESOURCE = "Portefeuille";
    private static final String UNKNOWN_RECIPIENT = "Aucun compte KobaPay ne correspond à ce numéro";
    private static final Duration RETRY_BACKOFF = Duration.ofMillis(200);

    private final WebClient webClient;
    private final UserWalletClientProperties properties;
    private final ServiceAccessTokenProvider accessTokens;

    public UserWalletClientImpl(@Qualifier("userWalletWebClient") WebClient webClient,
                                UserWalletClientProperties properties, ServiceAccessTokenProvider accessTokens) {
        this.webClient = webClient;
        this.properties = properties;
        this.accessTokens = accessTokens;
    }

    @Override
    public WalletView getWallet(Long walletId) {
        return call(webClient.get()
                .uri("/api/v1/wallets/{id}", walletId)
                .headers(h -> h.setBearerAuth(currentBearerToken()))
                .retrieve()
                .onStatus(HttpStatusCode::isError,
                        translateErrors(() -> new ResourceNotFoundException(WALLET_RESOURCE, walletId)))
                .bodyToMono(WalletView.class));
    }

    @Override
    public WalletView getWalletByUserId(Long userId) {
        return call(webClient.get()
                .uri("/api/v1/wallets/users/{userId}", userId)
                .headers(h -> h.setBearerAuth(currentBearerToken()))
                .retrieve()
                .onStatus(HttpStatusCode::isError,
                        translateErrors(() -> new ResourceNotFoundException(WALLET_RESOURCE + " de l'utilisateur", userId)))
                .bodyToMono(WalletView.class));
    }

    @Override
    public WalletView getWalletByPhoneNumber(String phoneNumber) {
        // Use a URI template so the '+' in numbers such as '+225...' is encoded as %2B.
        return call(webClient.get()
                .uri("/api/v1/wallets/phone?phoneNumber={phoneNumber}", phoneNumber)
                .headers(h -> h.setBearerAuth(currentBearerToken()))
                .retrieve()
                .onStatus(HttpStatusCode::isError,
                        translateErrors(() -> new BusinessRuleException(UNKNOWN_RECIPIENT)))
                .bodyToMono(WalletView.class));
    }

    @Override
    public BigDecimal credit(Long walletId, BigDecimal amount, UUID reference) {
        return changeBalance("credit", walletId, amount, reference);
    }

    @Override
    public BigDecimal debit(Long walletId, BigDecimal amount, UUID reference) {
        return changeBalance("debit", walletId, amount, reference);
    }

    /**
     * Moves a balance through the credit / debit routes of user-wallet-service, authenticated with the access
     * token of this service. The token is obtained BEFORE the timed call: fetching it may hit Keycloak over the
     * network (slow on the very first request), and that time must not count in the response timeout of the
     * wallet call, otherwise the fetch gets interrupted. Spring Security caches the token and renews it
     * before it expires, so it is still valid for the few retries of the call.
     */
    private BigDecimal changeBalance(String operation, Long walletId, BigDecimal amount, UUID reference) {
        String token = accessTokens.bearerToken();
        WalletView updated = call(webClient.post()
                .uri("/api/v1/wallets/{id}/{operation}", walletId, operation)
                .bodyValue(new BalanceChangeRequest(amount, reference))
                .headers(h -> h.setBearerAuth(token))
                .retrieve()
                .onStatus(HttpStatusCode::isError,
                        translateErrors(() -> new ResourceNotFoundException(WALLET_RESOURCE, walletId)))
                .bodyToMono(WalletView.class));
        return updated.balance();
    }

    /**
     * Returns the JWT of the user who called this service, so user-wallet-service applies its own
     * authentication and role checks to that same user. Read on the calling thread, before any retry.
     */
    private static String currentBearerToken() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            String header = attributes.getRequest().getHeader(HttpHeaders.AUTHORIZATION);
            if (header != null && header.startsWith("Bearer ")) {
                return header.substring("Bearer ".length());
            }
        }
        throw new AccessDeniedException("Aucun jeton à transmettre à user-wallet-service");
    }

    // ------------------------------------------------------------------ HTTP errors -> business exceptions

    /**
     * Converts an error response from user-wallet-service into an exception for this service.
     * {@code onNotFound} supplies the meaning of a 404 for the current request.
     */
    private Function<ClientResponse, Mono<? extends Throwable>> translateErrors(
            Supplier<RuntimeException> onNotFound) {
        return response -> response.bodyToMono(RemoteError.class)
                .map(RemoteError::message)
                .onErrorResume(unreadableBody -> Mono.empty())
                .defaultIfEmpty("HTTP " + response.statusCode().value())
                .map(message -> toException(response.statusCode(), message, onNotFound));
    }

    private RuntimeException toException(HttpStatusCode status, String remoteMessage,
                                         Supplier<RuntimeException> onNotFound) {
        int code = status.value();
        return switch (code) {
            case 404 -> onNotFound.get();
            case 422 -> new InsufficientBalanceException(remoteMessage);
            case 400, 409 -> new BusinessRuleException(remoteMessage);
            case 401 -> new UserWalletUnavailableException(
                    "Authentification refusée par user-wallet-service (jeton invalide ou expiré)", null, false);
            case 403 -> new AccessDeniedException("Accès refusé par user-wallet-service");
            default -> new UserWalletUnavailableException(
                    "user-wallet-service a répondu HTTP " + code, null, true);
        };
    }

    // ------------------------------------------------------------------ resilience + single blocking point

    /**
     * Applies a timeout and retries before blocking for the response.
     * <ul>
     *   <li>{@code timeout} applies to each attempt;</li>
     *   <li>only transient failures (network, timeout, 5xx) are retried, not business refusals
     *       (404, 422, etc.);</li>
     *   <li>retries are safe because reads are idempotent and balance changes use their reference.</li>
     * </ul>
     */
    private <T> T call(Mono<T> request) {
        T result = request
                .timeout(properties.responseTimeout())
                .onErrorMap(WebClientRequestException.class, UserWalletUnavailableException::new)
                .onErrorMap(TimeoutException.class, UserWalletUnavailableException::new)
                .retryWhen(Retry.backoff(properties.maxRetries(), RETRY_BACKOFF)
                        .filter(UserWalletClientImpl::isTransient)
                        .onRetryExhaustedThrow((spec, signal) -> signal.failure()))
                .block();
        if (result == null) {
            throw new UserWalletUnavailableException("Réponse vide de user-wallet-service", null, true);
        }
        return result;
    }

    private static boolean isTransient(Throwable failure) {
        return failure instanceof UserWalletUnavailableException unavailable && unavailable.isRetryable();
    }
}
