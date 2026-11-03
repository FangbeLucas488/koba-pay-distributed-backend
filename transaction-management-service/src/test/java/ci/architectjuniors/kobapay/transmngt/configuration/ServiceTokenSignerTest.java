package ci.architectjuniors.kobapay.transmngt.configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;

import ci.architectjuniors.kobapay.transmngt.configuration.properties.ServiceJwtProperties;
import ci.architectjuniors.kobapay.transmngt.service.ServiceTokenSigner;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;

/** The token must carry exactly one operation and be verifiable with the public key alone. */
@DisplayName("ServiceTokenSigner")
class ServiceTokenSignerTest {

    private static final UUID REFERENCE = UUID.fromString("3f2b8c1e-5d4a-4e9b-8a7c-1d2e3f4a5b6c");
    private static KeyPair keys;

    @BeforeAll
    static void generateKeys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keys = generator.generateKeyPair();
    }

    private static ServiceTokenSigner signerWith(String privateKey) {
        return new ServiceTokenSigner(new ServiceJwtProperties(privateKey, "transaction-management-service",
                "user-wallet-service", Duration.ofSeconds(30)));
    }

    private static String derPrivateKey() {
        return Base64.getEncoder().encodeToString(keys.getPrivate().getEncoded());
    }

    @Test
    @DisplayName("sign: binds the token to one operation, verifiable with the public key only")
    void sign_shouldBindTokenToOneOperation() {
        String token = signerWith(derPrivateKey()).sign("debit", 7L, new BigDecimal("5000"), REFERENCE);

        Claims claims = Jwts.parser().verifyWith(keys.getPublic())
                .requireIssuer("transaction-management-service").requireAudience("user-wallet-service")
                .build().parseSignedClaims(token).getPayload();

        assertThat(claims.get("op")).isEqualTo("debit");
        assertThat(((Number) claims.get("walletId")).longValue()).isEqualTo(7L);
        assertThat(claims.get("amount")).isEqualTo("5000");
        assertThat(claims.get("reference")).isEqualTo(REFERENCE.toString());
        assertThat(claims.getExpiration().getTime() - claims.getIssuedAt().getTime()).isEqualTo(30_000L);
    }

    @Test
    @DisplayName("sign: every token has its own id")
    void sign_shouldUseANewTokenIdEachTime() {
        ServiceTokenSigner signer = signerWith(derPrivateKey());

        String first = signer.sign("credit", 1L, BigDecimal.TEN, REFERENCE);
        String second = signer.sign("credit", 1L, BigDecimal.TEN, REFERENCE);

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    @DisplayName("constructor: accepts the key wrapped in PEM lines")
    void constructor_shouldAcceptPem() {
        String pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(keys.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----";

        assertThat(signerWith(pem).sign("credit", 1L, BigDecimal.TEN, REFERENCE)).isNotBlank();
    }

    @Test
    @DisplayName("constructor: refuses a value that is not a PKCS#8 RSA key")
    void constructor_shouldRefuseAnInvalidKey() {
        assertThatThrownBy(() -> signerWith("not-a-key"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PKCS#8");
    }
}
