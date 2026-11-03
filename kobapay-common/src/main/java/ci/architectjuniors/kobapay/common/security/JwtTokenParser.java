package ci.architectjuniors.kobapay.common.security;

import java.util.Optional;

import javax.crypto.SecretKey;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;

/** Verifies the signature, issuer and expiry of a JWT and extracts the caller (subject + role). */
public class JwtTokenParser implements TokenParser {

    private static final String ROLE_CLAIM = "role";

    private final SecretKey key;
    private final String issuer;

    public JwtTokenParser(JwtProperties props) {
        this.key = JwtKeys.fromSecret(props.secret());
        this.issuer = props.issuer();
    }

    @Override
    public Optional<AuthUser> parse(String token) {
        try {
            var claims = Jwts.parser().verifyWith(key).requireIssuer(issuer).build()
                    .parseSignedClaims(token).getPayload();
            String role = claims.get(ROLE_CLAIM, String.class);
            if (role == null) {
                return Optional.empty();
            }
            return Optional.of(new AuthUser(Long.parseLong(claims.getSubject()), Role.valueOf(role)));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
