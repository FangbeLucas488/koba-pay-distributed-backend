package ci.architectjuniors.kobapay.userwallet.wallet.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

import ci.architectjuniors.kobapay.userwallet.service.auth.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import ci.architectjuniors.kobapay.common.security.JwtProperties;
import ci.architectjuniors.kobapay.common.security.Role;
import ci.architectjuniors.kobapay.common.security.SecurityErrorHandler;
import ci.architectjuniors.kobapay.userwallet.configuration.InternalSecurityConfig;
import ci.architectjuniors.kobapay.userwallet.configuration.SecurityConfig;
import ci.architectjuniors.kobapay.userwallet.configuration.ServiceTokenGuard;
import ci.architectjuniors.kobapay.userwallet.controller.InternalWalletController;
import ci.architectjuniors.kobapay.userwallet.service.wallet.WalletService;
import io.jsonwebtoken.Jwts;

/**
 * Verifies that only a service token issued for the exact request can move a balance: a user JWT (even
 * an administrator's), a forged or expired token, and a genuine token reused for another amount, wallet
 * or operation are all refused.
 */
@WebMvcTest(InternalWalletController.class)
@EnableConfigurationProperties(JwtProperties.class)
@Import({ SecurityConfig.class, InternalSecurityConfig.class, JwtService.class, SecurityErrorHandler.class,
        ServiceTokenGuard.class })
@TestPropertySource(properties = {
        "app.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.jwt.expiration=30m",
        "app.jwt.issuer=koba-pay-test" })
class InternalWalletControllerSecurityTest {

    private static final UUID REFERENCE = UUID.fromString("11111111-1111-1111-1111-111111111111");
    // The service key pair stands for transaction-management-service; the other one is an attacker's.
    private static final KeyPair SERVICE_KEYS = newKeyPair();
    private static final KeyPair ATTACKER_KEYS = newKeyPair();

    @DynamicPropertySource
    static void servicePublicKey(DynamicPropertyRegistry registry) {
        registry.add("koba-pay.service-jwt.public-key",
                () -> Base64.getEncoder().encodeToString(SERVICE_KEYS.getPublic().getEncoded()));
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    JwtService jwt;
    @MockitoBean
    WalletService walletService;

    private static KeyPair newKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Builds a token exactly like transaction-management-service does. */
    private static String token(KeyPair signer, String operation, long walletId, String amount, Instant issuedAt,
            Duration lifetime) {
        return Jwts.builder()
                .issuer("transaction-management-service")
                .audience().add("user-wallet-service").and()
                .id(UUID.randomUUID().toString())
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(issuedAt.plus(lifetime)))
                .claim("op", operation)
                .claim("walletId", walletId)
                .claim("amount", amount)
                .claim("reference", REFERENCE.toString())
                .signWith(signer.getPrivate(), Jwts.SIG.RS256)
                .compact();
    }

    private static String validToken(String operation, long walletId) {
        return token(SERVICE_KEYS, operation, walletId, "1000", Instant.now(), Duration.ofSeconds(30));
    }

    private ResultActions call(String path, String bearer, long amount) throws Exception {
        String body = "{\"amount\": " + amount + ", \"reference\": \"" + REFERENCE + "\"}";
        return mvc.perform(post(path).header("Authorization", "Bearer " + bearer)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void userJwt_evenAdmin_cannotUseInternalRoutes_returns401() throws Exception {
        call("/internal/v1/wallets/1/credit", jwt.generate(1L, Role.ADMIN), 1000).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenSignedWithAnotherKey_returns401() throws Exception {
        String forged = token(ATTACKER_KEYS, "credit", 1, "1000", Instant.now(), Duration.ofSeconds(30));
        call("/internal/v1/wallets/1/credit", forged, 1000).andExpect(status().isUnauthorized());
    }

    @Test
    void expiredToken_returns401() throws Exception {
        String expired = token(SERVICE_KEYS, "credit", 1, "1000", Instant.now().minusSeconds(120),
                Duration.ofSeconds(30));
        call("/internal/v1/wallets/1/credit", expired, 1000).andExpect(status().isUnauthorized());
    }

    @Test
    void longLivedToken_returns401() throws Exception {
        String longLived = token(SERVICE_KEYS, "credit", 1, "1000", Instant.now(), Duration.ofMinutes(10));
        call("/internal/v1/wallets/1/credit", longLived, 1000).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenForTheSameRequest_returns200() throws Exception {
        call("/internal/v1/wallets/1/credit", validToken("credit", 1), 1000).andExpect(status().isOk());
    }

    @Test
    void tokenReusedForAnotherAmount_returns403() throws Exception {
        call("/internal/v1/wallets/1/credit", validToken("credit", 1), 999_999).andExpect(status().isForbidden());
    }

    @Test
    void creditTokenReusedForDebit_returns403() throws Exception {
        call("/internal/v1/wallets/1/debit", validToken("credit", 1), 1000).andExpect(status().isForbidden());
    }

    @Test
    void tokenReusedForAnotherWallet_returns403() throws Exception {
        call("/internal/v1/wallets/2/credit", validToken("credit", 1), 1000).andExpect(status().isForbidden());
    }
}
