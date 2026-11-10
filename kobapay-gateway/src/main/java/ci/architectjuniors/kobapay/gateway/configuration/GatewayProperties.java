package ci.architectjuniors.kobapay.gateway.configuration;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

/**
 * Settings of the gateway ({@code koba-pay.gateway.*}).
 *
 * <p>The two Keycloak addresses are deliberately separate: the {@code issuer} is the public address of the realm
 * (the {@code iss} claim of every token, it never changes), whereas {@code jwkSetUri} is the address this
 * application really uses to download the public keys (inside Docker: {@code http://keycloak:8080/...}).
 *
 * @param issuer         expected {@code iss} claim, e.g. {@code http://localhost:8180/realms/kobapay}
 * @param jwkSetUri      where the realm public keys are downloaded
 * @param allowedOrigins browser origins allowed to call the API (CORS), e.g. the Angular front
 */
@Validated
@ConfigurationProperties(prefix = "koba-pay.gateway")
public record GatewayProperties(
        @NotBlank String issuer,
        @NotBlank String jwkSetUri,
        @NotEmpty List<String> allowedOrigins) {
}
