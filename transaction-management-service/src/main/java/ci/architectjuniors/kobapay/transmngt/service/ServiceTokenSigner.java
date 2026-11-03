package ci.architectjuniors.kobapay.transmngt.service;

import java.math.BigDecimal;
import java.security.PrivateKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import ci.architectjuniors.kobapay.transmngt.configuration.properties.ServiceJwtProperties;
import org.springframework.stereotype.Component;

import io.jsonwebtoken.Jwts;

/**
 * Signs the token that authenticates this service to user-wallet-service on its internal routes.
 *
 * <p>The token is valid for <b>one operation only</b>: operation, wallet, amount and reference are
 * claims, and user-wallet-service refuses it if the request it accompanies differs. Combined with a
 * short lifetime and the idempotent reference, a leaked token cannot move any other money, and
 * user-wallet-service (which only has the public key) cannot be used to forge one.
 */
@Component
public class ServiceTokenSigner {

    private final PrivateKey key;
    private final String issuer;
    private final String audience;
    private final Duration ttl;

    public ServiceTokenSigner(ServiceJwtProperties properties) {
        this.key = ServiceKeys.privateKey(properties.privateKey());
        this.issuer = properties.issuer();
        this.audience = properties.audience();
        this.ttl = properties.ttl();
    }

    /**
     * @param operation {@code credit} or {@code debit}, as in the internal route
     * @return a compact RS256 JWT to send as {@code Authorization: Bearer ...}
     */
    public String sign(String operation, Long walletId, BigDecimal amount, UUID reference) {
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer(issuer)
                .audience().add(audience).and()
                .id(UUID.randomUUID().toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .claim("op", operation)
                .claim("walletId", walletId)
                .claim("amount", amount.toPlainString())
                .claim("reference", reference.toString())
                .signWith(key, Jwts.SIG.RS256)
                .compact();
    }
}
