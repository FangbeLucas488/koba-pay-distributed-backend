package ci.architectjuniors.kobapay.gateway.configuration;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

/**
 * Settings of the gateway ({@code koba-pay.gateway.*}).
 * @param allowedOrigins browser origins allowed to call the API (CORS), e.g. the Angular front
 */
@Validated
@ConfigurationProperties(prefix = "koba-pay.gateway")
public record GatewayProperties(
        @NotEmpty List<String> allowedOrigins) {
}
