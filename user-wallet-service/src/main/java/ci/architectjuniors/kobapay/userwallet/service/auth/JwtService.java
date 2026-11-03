package ci.architectjuniors.kobapay.userwallet.service.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

import javax.crypto.SecretKey;

import org.springframework.stereotype.Service;

import ci.architectjuniors.kobapay.common.security.AuthUser;
import ci.architectjuniors.kobapay.common.security.JwtKeys;
import ci.architectjuniors.kobapay.common.security.JwtProperties;
import ci.architectjuniors.kobapay.common.security.JwtTokenParser;
import ci.architectjuniors.kobapay.common.security.Role;
import ci.architectjuniors.kobapay.common.security.TokenParser;
import io.jsonwebtoken.Jwts;

/** Issues access tokens; verification is delegated to the shared {@link JwtTokenParser}. */
@Service
public class JwtService implements TokenParser {

    private final SecretKey key;
    private final Duration ttl;
    private final String issuer;
    private final JwtTokenParser parser;

    public JwtService(JwtProperties props) {
        this.key = JwtKeys.fromSecret(props.secret());
        this.ttl = props.expiration();
        this.issuer = props.issuer();
        this.parser = new JwtTokenParser(props);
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
    @Override
    public Optional<AuthUser> parse(String token) {
        return parser.parse(token);
    }
}
