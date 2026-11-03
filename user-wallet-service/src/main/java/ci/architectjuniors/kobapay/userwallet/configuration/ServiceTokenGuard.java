package ci.architectjuniors.kobapay.userwallet.configuration;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import ci.architectjuniors.kobapay.userwallet.configuration.properties.ServiceJwtProperties;
import ci.architectjuniors.kobapay.userwallet.model.dto.ServiceCall;
import ci.architectjuniors.kobapay.userwallet.service.auth.ServiceKeys;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import ci.architectjuniors.kobapay.userwallet.model.dto.wallet.WalletMovementRequest;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;

/**
 * Authenticates calls from other KobaPay services on the internal routes.
 *
 * <p>The caller signs one short-lived RS256 token <b>per operation</b> (operation, wallet, amount and
 * reference are claims); this service only holds the public key, so it can verify tokens but never
 * forge one. {@link #parse} checks the token itself; {@link #allows} (used by {@code @PreAuthorize})
 * checks that the token is exactly the request being made, so a stolen token cannot be reused for
 * another amount, wallet or operation.
 */
@Component("serviceTokenGuard")
public class ServiceTokenGuard {

    private static final String RS256 = "RS256";
    private static final String CLAIM_OPERATION = "op";
    private static final String CLAIM_WALLET = "walletId";
    private static final String CLAIM_AMOUNT = "amount";
    private static final String CLAIM_REFERENCE = "reference";

    private final JwtParser parser;
    private final Duration maxLifetime;

    public ServiceTokenGuard(ServiceJwtProperties properties) {
        this.parser = Jwts.parser()
                .verifyWith(ServiceKeys.publicKey(properties.publicKey()))
                .requireIssuer(properties.issuer())
                .requireAudience(properties.audience())
                .clockSkewSeconds(properties.clockSkew().toSeconds())
                .build();
        this.maxLifetime = properties.maxLifetime();
    }

    /** Returns an empty result for any forged, expired, long-lived, incomplete or malformed token. */
    public Optional<ServiceCall> parse(String token) {
        try {
            Jws<Claims> jws = parser.parseSignedClaims(token);
            if (!RS256.equals(jws.getHeader().getAlgorithm())) {
                return Optional.empty();
            }
            Claims claims = jws.getPayload();
            // jjwt does not require these claims by default; a token without an expiry would never die.
            if (claims.getId() == null || claims.getIssuedAt() == null || claims.getExpiration() == null) {
                return Optional.empty();
            }
            long lifetimeMillis = claims.getExpiration().getTime() - claims.getIssuedAt().getTime();
            if (lifetimeMillis > maxLifetime.toMillis()) {
                return Optional.empty();
            }
            if (!(claims.get(CLAIM_WALLET) instanceof Number walletId)) {
                return Optional.empty();
            }
            return Optional.of(new ServiceCall(
                    text(claims, CLAIM_OPERATION),
                    walletId.longValue(),
                    new BigDecimal(text(claims, CLAIM_AMOUNT)),
                    UUID.fromString(text(claims, CLAIM_REFERENCE)),
                    claims.getId()));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** True only when the authenticated token was issued for exactly this operation, wallet, amount and reference. */
    public boolean allows(Authentication authentication, String operation, Long walletId,
            WalletMovementRequest request) {
        return authentication != null
                && authentication.getPrincipal() instanceof ServiceCall call
                && request != null && request.amount() != null && request.reference() != null
                && call.operation().equals(operation)
                && call.walletId().equals(walletId)
                && call.reference().equals(request.reference())
                && call.amount().compareTo(request.amount()) == 0;
    }

    private static String text(Claims claims, String name) {
        if (claims.get(name) instanceof String value) {
            return value;
        }
        throw new IllegalArgumentException("Missing or invalid claim: " + name);
    }
}
