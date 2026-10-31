package ci.architectjuniors.kobapay.transmngt.client;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.function.Supplier;

import ci.architectjuniors.kobapay.transmngt.exception.BusinessRuleException;
import ci.architectjuniors.kobapay.transmngt.exception.InsufficientBalanceException;
import ci.architectjuniors.kobapay.transmngt.exception.ResourceNotFoundException;
import ci.architectjuniors.kobapay.transmngt.exception.UserWalletUnavailableException;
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
 * Appels vers user-wallet-service avec le {@link WebClient} de Spring (Reactor Netty).
 *
 * <p>
 * Le pipeline réactif est construit méthode par méthode, puis passe par {@link #call(Mono)} qui
 * est le SEUL endroit où il devient bloquant : ce microservice est un service Spring MVC
 * (un thread par requête), le {@code block()} y est volontaire et sans danger.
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
        // Variable de template (et non concaténation) : le "+" de "+225..." est encodé en %2B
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

    // ------------------------------------------------------------------ erreurs HTTP -> exceptions métier

    /**
     * Transforme une réponse d'erreur de user-wallet-service en exception de ce service.
     * {@code onNotFound} dit ce que signifie un 404 pour l'appel en cours (portefeuille inconnu,
     * destinataire inconnu...).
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

    // ------------------------------------------------------------------ résilience + point de blocage unique

    /**
     * Ajoute délai maximal et nouvelles tentatives, puis bloque.
     * <ul>
     *   <li>{@code timeout} s'applique à chaque tentative ;</li>
     *   <li>seules les pannes transitoires sont rejouées (réseau, délai, 5xx), jamais un refus métier
     *       (404, 422...) ;</li>
     *   <li>rejouer est sans risque : lectures idempotentes, crédits/débits protégés par leur référence.</li>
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
