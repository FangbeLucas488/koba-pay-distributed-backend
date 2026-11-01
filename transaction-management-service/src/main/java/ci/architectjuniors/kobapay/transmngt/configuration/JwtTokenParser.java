package ci.architectjuniors.kobapay.transmngt.configuration;

import java.util.Optional;

import javax.crypto.SecretKey;

import org.springframework.stereotype.Component;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

@Component
public class JwtTokenParser {

    private final SecretKey key;
    private final String issuer;

    public JwtTokenParser(JwtProperties props) {
        byte[] secret = decodeSecret(props.secret());
        if (secret.length < 32) {
            throw new IllegalStateException("app.jwt.secret doit faire au moins 256 bits (32 octets décodés)");
        }
        this.key = Keys.hmacShaKeyFor(secret);
        this.issuer = props.issuer();
    }

    private static byte[] decodeSecret(String raw) {
        String s = raw.trim();
        boolean urlSafe = s.indexOf('-') >= 0 || s.indexOf('_') >= 0;
        return (urlSafe ? Decoders.BASE64URL : Decoders.BASE64).decode(s);
    }

    /** Returns an empty result for invalid, expired, forged, or malformed tokens. */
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
