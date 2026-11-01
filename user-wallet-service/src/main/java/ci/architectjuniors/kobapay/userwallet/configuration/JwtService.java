package ci.architectjuniors.kobapay.userwallet.configuration;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

import javax.crypto.SecretKey;

import ci.architectjuniors.kobapay.userwallet.model.entity.Role;
import org.springframework.stereotype.Service;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

@Service
public class JwtService {

    private final SecretKey key;
    private final Duration ttl;
    private final String issuer;

    public JwtService(JwtProperties props) {
        byte[] secret = decodeSecret(props.secret());
        if (secret.length < 32) {
            throw new IllegalStateException("app.jwt.secret doit faire au moins 256 bits (32 octets décodés)");
        }
        this.key = Keys.hmacShaKeyFor(secret);
        this.ttl = props.expiration();
        this.issuer = props.issuer();
    }

    private static byte[] decodeSecret(String raw) {
        String s = raw.trim();
        boolean urlSafe = s.indexOf('-') >= 0 || s.indexOf('_') >= 0;
        return (urlSafe ? Decoders.BASE64URL : Decoders.BASE64).decode(s);
    }

    public String generate(Long userId, Role role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer(issuer)
                .subject(String.valueOf(userId))
                .claim("role", role.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(key)
                .compact();
    }

    public long expiresInSeconds() {
        return ttl.toSeconds();
    }

    /** Returns an empty result for any invalid, expired, forged, or malformed token. */
    public Optional<AuthUser> parse(String token) {
        try {
            var claims = Jwts.parser().verifyWith(key).requireIssuer(issuer).build()
                    .parseSignedClaims(token).getPayload();
            return Optional.of(new AuthUser(Long.parseLong(claims.getSubject()),
                    Role.valueOf(claims.get("role", String.class))));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}