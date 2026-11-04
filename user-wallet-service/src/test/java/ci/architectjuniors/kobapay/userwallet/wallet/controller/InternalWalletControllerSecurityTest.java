package ci.architectjuniors.kobapay.userwallet.wallet.controller;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import ci.architectjuniors.kobapay.common.security.JwtProperties;
import ci.architectjuniors.kobapay.common.security.Role;
import ci.architectjuniors.kobapay.common.security.SecurityErrorHandler;
import ci.architectjuniors.kobapay.userwallet.configuration.InternalSecurityConfig;
import ci.architectjuniors.kobapay.userwallet.configuration.SecurityConfig;
import ci.architectjuniors.kobapay.userwallet.controller.InternalWalletController;
import ci.architectjuniors.kobapay.userwallet.service.auth.JwtService;
import ci.architectjuniors.kobapay.userwallet.service.wallet.WalletService;

/**
 * Who may move a balance: only a caller holding an access token whose scope matches the route.
 * The signature, issuer and audience checks belong to Spring's JwtDecoder (stubbed here); these tests
 * cover our own rules: the scope per route, and the refusal of user tokens.
 */
@WebMvcTest(InternalWalletController.class)
@EnableConfigurationProperties(JwtProperties.class)
@Import({ SecurityConfig.class, InternalSecurityConfig.class, JwtService.class, SecurityErrorHandler.class })
@TestPropertySource(properties = {
        "app.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.jwt.expiration=30m",
        "app.jwt.issuer=koba-pay-test" })
class InternalWalletControllerSecurityTest {

    private static final String BODY = "{\"amount\": 1000, \"reference\": \"" + UUID.randomUUID() + "\"}";

    @Autowired
    MockMvc mvc;
    @Autowired
    JwtService jwt;
    @MockitoBean
    WalletService walletService;
    @MockitoBean
    JwtDecoder serviceJwtDecoder;

    @BeforeEach
    void rejectTokensNotIssuedByAuthServer() {
        // A user token (HS256) is not signed by auth-server: the real decoder refuses it the same way.
        when(serviceJwtDecoder.decode(anyString())).thenThrow(new BadJwtException("Invalid signature"));
    }

    private ResultActions call(String path, String scope) throws Exception {
        var request = post(path).contentType(MediaType.APPLICATION_JSON).content(BODY);
        return mvc.perform(scope == null ? request
                : request.with(jwt().authorities(new SimpleGrantedAuthority("SCOPE_" + scope))));
    }

    @Test
    void userJwt_evenAdmin_cannotUseInternalRoutes_returns401() throws Exception {
        mvc.perform(post("/internal/v1/wallets/1/credit").contentType(MediaType.APPLICATION_JSON).content(BODY)
                .header("Authorization", "Bearer " + jwt.generate(1L, Role.ADMIN)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void noToken_returns401() throws Exception {
        call("/internal/v1/wallets/1/credit", null).andExpect(status().isUnauthorized());
    }

    @Test
    void creditScope_canCredit_returns200() throws Exception {
        call("/internal/v1/wallets/1/credit", "wallet:credit").andExpect(status().isOk());
    }

    @Test
    void debitScope_canDebit_returns200() throws Exception {
        call("/internal/v1/wallets/1/debit", "wallet:debit").andExpect(status().isOk());
    }

    @Test
    void creditScope_cannotDebit_returns403() throws Exception {
        call("/internal/v1/wallets/1/debit", "wallet:credit").andExpect(status().isForbidden());
    }

    @Test
    void debitScope_cannotCredit_returns403() throws Exception {
        call("/internal/v1/wallets/1/credit", "wallet:debit").andExpect(status().isForbidden());
    }
}
