package ci.architectjuniors.kobapay.transmngt.configuration;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Configuration for calls to user-wallet-service ({@code koba-pay.user-wallet.*}).
 *
 * @param baseUrl         for example, http://localhost:8080
 * @param apiKey          service-to-service key sent in the {@code X-Internal-Api-Key} header
 * @param responseTimeout maximum duration of one attempt, including connection and response
 * @param maxRetries      retries after a transient failure (0 = none); retries are safe because
 *                        reads are idempotent and balance changes use an idempotency reference
 */
@Validated
@ConfigurationProperties(prefix = "koba-pay.user-wallet")
public record UserWalletClientProperties(
        @NotBlank String baseUrl,
        @NotBlank String apiKey,
        @NotNull @DefaultValue("5s") Duration responseTimeout,
        @Min(0) @DefaultValue("2") int maxRetries) {
}
