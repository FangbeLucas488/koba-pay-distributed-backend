package ci.architectjuniors.kobapay.common.security;

import javax.crypto.SecretKey;

import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

/** Builds the HMAC signing key from the configured secret. */
public final class JwtKeys {

    private static final int MIN_KEY_BYTES = 32;

    private JwtKeys() {
    }

    public static SecretKey fromSecret(String rawSecret) {
        String secret = rawSecret.trim();
        boolean urlSafe = secret.indexOf('-') >= 0 || secret.indexOf('_') >= 0;
        byte[] bytes = (urlSafe ? Decoders.BASE64URL : Decoders.BASE64).decode(secret);
        if (bytes.length < MIN_KEY_BYTES) {
            throw new IllegalStateException("app.jwt.secret must be at least 256 bits (32 decoded bytes)");
        }
        return Keys.hmacShaKeyFor(bytes);
    }
}
