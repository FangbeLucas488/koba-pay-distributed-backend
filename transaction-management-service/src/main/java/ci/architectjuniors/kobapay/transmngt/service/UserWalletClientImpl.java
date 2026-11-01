package ci.architectjuniors.kobapay.transmngt.service;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.function.Supplier;

import ci.architectjuniors.kobapay.transmngt.configuration.UserWalletClientProperties;
import ci.architectjuniors.kobapay.transmngt.exception.*;
import ci.architectjuniors.kobapay.transmngt.model.dto.BalanceChangeRequest;
import ci.architectjuniors.kobapay.transmngt.model.dto.WalletView;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

/**
 * Calls user-wallet-service through Spring's {@link WebClient} (Reactor Netty).
 *
 * <p>
 * Reactive pipelines are built by each method and become blocking only in {@link #call(Mono)}.
 * This service uses Spring MVC (one thread per request), so calling {@code block()} there is
 * intentional.
 */
@Slf4j
@Component
public class UserWalletClientImpl implements UserWalletClient {

    private static final String WALLET_RESOURCE = "Portefeuille";
    private static final String UNKNOWN_RECIPIENT = "Aucun compte KobaPay ne correspond à ce numéro";
    private static final Duration RETRY_BACKOFF = Duration.ofMillis(200);

    private final WebClient webClient;
    private final UserWalletClientProperties properties;

    public UserWalletClientImpl(@Qualifier("userWalletWebClient") WebClient webClient,
            UserWalletClientProperties properties) {
        this.webClient = webClient;
        this.properties = properties;
    }

    @Override
    public WalletView getWallet(Long walletId) {
        return call(webClient.get()
                .uri("/internal/wallets/{id}", walletId)
                .retrieve()
                .onStatus(HttpStatusCode::isError,
                        translateErrors(() -> new ResourceNotFoundException(WALLET_RESOURCE, walletId)))
                .bodyToMono(WalletView.class));
    }

    @Override
    public WalletView getWalletByUserId(Long userId) {
        return call(webClient.get()
                .uri("/internal/wallets/by-user/{userId}", userId)
                .retrieve()
                .onStatus(HttpStatusCode::isError,
                        translateErrors(() -> new ResourceNotFoundException(WALLET_RESOURCE + " de l'utilisateur", userId)))
                .bodyToMono(WalletView.class));
    }

    @Override
    public WalletView getWalletByPhoneNumber(String phoneNumber) {
        // Use a URI template so the '+' in numbers such as '+225...' is encoded as %2B.
        return call(webClient.get()
                .uri("/internal/wallets/by-phone?phoneNumber={phoneNumber}", phoneNumber)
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

    private BigDecimal changeBalance(String operation, Long walletId, BigDecimal amount, UUID reference) {
        WalletView updated = call(webClient.post()
                .uri("/internal/wallets/{id}/{operation}", walletId, operation)
                .bodyValue(new BalanceChangeRequest(amount, reference))
                .retrieve()
                .onStatus(HttpStatusCode::isError,
                        translateErrors(() -> new ResourceNotFoundException(WALLET_RESOURCE, walletId)))
                .bodyToMono(WalletView.class));
        return updated.balance();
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
            case 401, 403 -> {
                log.error("user-wallet-service refuse la clé inter-services (HTTP {}) : "
                        + "vérifier INTERNAL_API_KEY des deux services", code);
                yield new UserWalletUnavailableException(
                        "Authentification entre services refusée", null, false);
            }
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
