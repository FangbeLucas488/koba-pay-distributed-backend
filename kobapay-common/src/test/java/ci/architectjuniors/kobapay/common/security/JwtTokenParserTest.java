package ci.architectjuniors.kobapay.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Date;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.jsonwebtoken.Jwts;

@DisplayName("JwtTokenParser")
class JwtTokenParserTest {

    // 32 bytes, Base64-encoded
    private static final String SECRET = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
    private static final String ISSUER = "koba-pay-test";

    private final JwtProperties properties = new JwtProperties(SECRET, Duration.ofHours(1), ISSUER);
    private final JwtTokenParser parser = new JwtTokenParser(properties);

    private String token(String secret, String issuer, String role, long expiresInMillis) {
        return Jwts.builder().issuer(issuer).subject("42").claim("role", role)
                .expiration(new Date(System.currentTimeMillis() + expiresInMillis))
                .signWith(JwtKeys.fromSecret(secret)).compact();
    }

    @Test
    @DisplayName("a valid token yields the caller id and role")
    void parse_validToken() {
        assertThat(parser.parse(token(SECRET, ISSUER, "ADMIN", 60_000)))
                .contains(new AuthUser(42L, Role.ADMIN));
    }

    @Test
    @DisplayName("expired, wrong-issuer, forged and role-less tokens are rejected")
    void parse_invalidTokens() {
        String otherSecret = "QUJDREVGR0hJSktMTU5PUFFSU1RVVldYWVowMTIzNDU=";
        assertThat(parser.parse(token(SECRET, ISSUER, "USER", -1_000))).isEmpty();
        assertThat(parser.parse(token(SECRET, "someone-else", "USER", 60_000))).isEmpty();
        assertThat(parser.parse(token(otherSecret, ISSUER, "USER", 60_000))).isEmpty();
        assertThat(parser.parse(token(SECRET, ISSUER, null, 60_000))).isEmpty();
        assertThat(parser.parse("not-a-jwt")).isEmpty();
    }
}
