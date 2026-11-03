package ci.architectjuniors.kobapay.userwallet.configuration.properties;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Refresh token settings (prefix "app.refresh-token" in
 * application.yml).
 */
@ConfigurationProperties(prefix = "app.refresh-token")
public record RefreshTokenProperties(@DefaultValue("30d") Duration expiration) {
}